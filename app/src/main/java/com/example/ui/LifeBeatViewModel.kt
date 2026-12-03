package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.example.audio.AudioSpectrumFrame
import com.example.audio.AudioTrackItem
import com.example.audio.EqualizerAudioProcessor
import com.example.audio.LifeBeatAudioEngine
import com.example.audio.PlaybackSnapshot
import com.example.conway.ConwayEngine
import com.example.conway.ConwayMode
import com.example.conway.ConwayPattern
import com.example.conway.ConwayRenderState
import com.example.data.EqPresetEntity
import com.example.data.LifeBeatDatabase
import com.example.data.MusicLibraryRepository
import com.example.data.PlaylistEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class PlayerDestination {
    VISUALIZER,
    PLAYLISTS,
    EQUALIZER
}

data class EqualizerUiState(
    val enabled: Boolean = true,
    val preampDb: Float = 0f,
    val bandsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val activePresetId: Long? = null
)

@OptIn(UnstableApi::class)
class LifeBeatViewModel(application: Application) : AndroidViewModel(application) {

    private val database = LifeBeatDatabase.getInstance(application)
    private val repository = MusicLibraryRepository(application, database.lifeBeatDao())
    private val audioEngine = LifeBeatAudioEngine(application, viewModelScope)
    private val conwayEngine = ConwayEngine()

    private val _destination = MutableStateFlow(PlayerDestination.VISUALIZER)
    val destination: StateFlow<PlayerDestination> = _destination.asStateFlow()

    val playbackState: StateFlow<PlaybackSnapshot> = audioEngine.playbackState
    val spectrumState: StateFlow<AudioSpectrumFrame> = audioEngine.spectrumFlow

    private val _conwayMode = MutableStateFlow(ConwayMode.BEAT_PULSE)
    val conwayMode: StateFlow<ConwayMode> = _conwayMode.asStateFlow()

    private val _isConwayRunning = MutableStateFlow(true)
    val isConwayRunning: StateFlow<Boolean> = _isConwayRunning.asStateFlow()

    private val _conwayState = MutableStateFlow(conwayEngine.snapshot())
    val conwayState: StateFlow<ConwayRenderState> = _conwayState.asStateFlow()

    val playlists: StateFlow<List<PlaylistEntity>> = repository.allPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLibraryTracks: StateFlow<List<AudioTrackItem>> = repository.allTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedPlaylistId = MutableStateFlow<Long>(1L)
    val selectedPlaylistId: StateFlow<Long> = _selectedPlaylistId.asStateFlow()

    private val _activePlaylistId = MutableStateFlow<Long>(1L)
    val activePlaylistId: StateFlow<Long> = _activePlaylistId.asStateFlow()

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    val selectedPlaylistTracks: StateFlow<List<AudioTrackItem>> = _selectedPlaylistId
        .flatMapLatest { id ->
            if (id <= 0L) flowOf(emptyList()) else repository.observePlaylistTracks(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val eqPresets: StateFlow<List<EqPresetEntity>> = repository.allEqPresets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _eqState = MutableStateFlow(EqualizerUiState())
    val eqState: StateFlow<EqualizerUiState> = _eqState.asStateFlow()

    private var initialQueueLoaded = false

    init {
        viewModelScope.launch {
            val defaultId = repository.initializeDefaults()
            _selectedPlaylistId.value = defaultId
            _activePlaylistId.value = defaultId

            // Load initial tracks into ExoPlayer queue (ready to play immediately)
            repository.observePlaylistTracks(defaultId).collect { tracks ->
                if (!initialQueueLoaded && tracks.isNotEmpty()) {
                    initialQueueLoaded = true
                    audioEngine.setQueue(tracks, startIndex = 0, playImmediately = false)
                }
            }
        }

        // Sync active preset id on first load
        viewModelScope.launch {
            eqPresets.collect { presets ->
                if (_eqState.value.activePresetId == null && presets.isNotEmpty()) {
                    val flat = presets.first()
                    applyEqPreset(flat)
                }
            }
        }

        startConwayLoop()
    }

    private fun startConwayLoop() {
        viewModelScope.launch(Dispatchers.Default) {
            var accumulatorMs = 0L
            val tickSliceMs = 33L
            while (isActive) {
                val running = _isConwayRunning.value
                val pb = playbackState.value
                val spec = spectrumState.value
                val mode = _conwayMode.value

                if (running) {
                    // React to incoming sound
                    conwayEngine.reactToAudio(mode, spec, pb.isPlaying)

                    // Adaptive Conway step interval driven by audio energy & playback speed
                    val baseIntervalMs = when {
                        pb.isPlaying -> {
                            val energyBoost = (spec.rms * 75f + spec.beatIntensity * 45f).toLong()
                            val speedFactor = pb.speed.coerceIn(0.4f, 2.2f)
                            ((145L - energyBoost).coerceAtLeast(48L) / speedFactor).toLong().coerceIn(40L, 260L)
                        }
                        else -> 180L
                    }

                    accumulatorMs += tickSliceMs
                    if (accumulatorMs >= baseIntervalMs) {
                        accumulatorMs = 0L
                        conwayEngine.stepGeneration()
                    } else {
                        conwayEngine.decayTrailsOnly()
                    }
                    _conwayState.value = conwayEngine.snapshot()
                }
                delay(tickSliceMs)
            }
        }
    }

    fun navigateTo(dest: PlayerDestination) {
        _destination.value = dest
    }

    // --- Playback Controls ---
    fun togglePlayPause() = audioEngine.togglePlayPause()
    fun seekTo(posMs: Long) = audioEngine.seekTo(posMs)
    fun skipToNext() = audioEngine.skipToNext()
    fun skipToPrevious() = audioEngine.skipToPrevious()
    fun cycleLoopMode() = audioEngine.cycleLoopMode()
    fun toggleShuffle() = audioEngine.toggleShuffle()
    fun setSpeed(speed: Float) = audioEngine.setSpeed(speed)
    fun setPitchSemitones(semitones: Float) = audioEngine.setPitchSemitones(semitones)

    fun playPlaylistTrack(playlistId: Long, tracks: List<AudioTrackItem>, index: Int) {
        if (tracks.isEmpty()) return
        _activePlaylistId.value = playlistId
        audioEngine.setQueue(tracks, startIndex = index, playImmediately = true)
    }

    // --- Conway Controls ---
    fun setConwayMode(mode: ConwayMode) {
        _conwayMode.value = mode
        if (mode == ConwayMode.HARMONIC_KALEIDOSCOPE) {
            conwayEngine.seedPattern(ConwayPattern.PULSAR)
            _conwayState.value = conwayEngine.snapshot()
        }
    }

    fun toggleConwayRunning() {
        _isConwayRunning.update { !it }
    }

    fun clearConwayGrid() {
        conwayEngine.clear()
        _conwayState.value = conwayEngine.snapshot()
    }

    fun seedConwayPattern(pattern: ConwayPattern) {
        conwayEngine.seedPattern(pattern)
        _conwayState.value = conwayEngine.snapshot()
    }

    fun stepConwayOnce() {
        conwayEngine.stepGeneration()
        _conwayState.value = conwayEngine.snapshot()
    }

    fun paintConwayCell(col: Int, row: Int) {
        conwayEngine.paintCell(col, row, brushRadius = 1, zone = 2)
        _conwayState.value = conwayEngine.snapshot()
    }

    // --- Playlists & Library ---
    fun selectPlaylist(playlistId: Long) {
        _selectedPlaylistId.value = playlistId
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            val newId = repository.createPlaylist(name)
            _selectedPlaylistId.value = newId
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, newName)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            val fallback = playlists.value.firstOrNull { it.id != playlistId }?.id ?: 1L
            _selectedPlaylistId.value = fallback
        }
    }

    fun addTrackToSelectedPlaylist(trackId: Long) {
        val targetId = _selectedPlaylistId.value
        viewModelScope.launch {
            repository.addTrackToPlaylist(targetId, trackId)
        }
    }

    fun removeTrackFromSelectedPlaylist(trackId: Long) {
        val targetId = _selectedPlaylistId.value
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(targetId, trackId)
        }
    }

    fun moveTrackInSelectedPlaylist(fromIdx: Int, toIdx: Int) {
        val targetId = _selectedPlaylistId.value
        val currentList = selectedPlaylistTracks.value
        viewModelScope.launch {
            repository.moveTrackInPlaylist(targetId, currentList, fromIdx, toIdx)
        }
    }

    fun importAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val targetId = _selectedPlaylistId.value
        viewModelScope.launch {
            repository.importAudioUris(uris, targetId)
        }
    }

    // --- Equalizer Controls ---
    fun toggleEqEnabled() {
        _eqState.update { state ->
            val updated = state.copy(enabled = !state.enabled)
            pushEqToEngine(updated)
            updated
        }
    }

    fun setEqBandGain(bandIndex: Int, gainDb: Float) {
        if (bandIndex !in 0..4) return
        val clamped = gainDb.coerceIn(
            EqualizerAudioProcessor.MIN_DB,
            EqualizerAudioProcessor.MAX_DB
        )
        _eqState.update { state ->
            val newBands = state.bandsDb.toMutableList()
            newBands[bandIndex] = clamped
            val updated = state.copy(bandsDb = newBands, activePresetId = null)
            pushEqToEngine(updated)
            updated
        }
    }

    fun setEqPreamp(preampDb: Float) {
        val clamped = preampDb.coerceIn(-6f, 6f)
        _eqState.update { state ->
            val updated = state.copy(preampDb = clamped, activePresetId = null)
            pushEqToEngine(updated)
            updated
        }
    }

    fun applyEqPreset(preset: EqPresetEntity) {
        _eqState.update { state ->
            val updated = state.copy(
                bandsDb = preset.toBandList(),
                preampDb = preset.preampDb,
                activePresetId = preset.id
            )
            pushEqToEngine(updated)
            updated
        }
    }

    fun saveCustomEqPreset(name: String) {
        val state = _eqState.value
        viewModelScope.launch {
            repository.saveCustomEqPreset(name, state.bandsDb, state.preampDb)
        }
    }

    fun deleteCustomEqPreset(presetId: Long) {
        viewModelScope.launch {
            repository.deleteCustomEqPreset(presetId)
        }
    }

    private fun pushEqToEngine(state: EqualizerUiState) {
        audioEngine.updateEqualizer(
            EqualizerAudioProcessor.EqParams(
                enabled = state.enabled,
                preampDb = state.preampDb,
                bandGainsDb = state.bandsDb
            )
        )
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
    }
}
