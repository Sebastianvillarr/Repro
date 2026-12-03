package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.audio.PlaybackSnapshot
import com.example.ui.components.SpeedPitchBottomDock
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.VisualizerPlayerScreen
import com.example.ui.theme.BioCyan
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ElectricMint
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian

@Composable
fun LifeBeatApp(
    viewModel: LifeBeatViewModel = viewModel()
) {
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val spectrum by viewModel.spectrumState.collectAsStateWithLifecycle()
    val conwayState by viewModel.conwayState.collectAsStateWithLifecycle()
    val conwayMode by viewModel.conwayMode.collectAsStateWithLifecycle()
    val isConwayRunning by viewModel.isConwayRunning.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsStateWithLifecycle()
    val activePlaylistId by viewModel.activePlaylistId.collectAsStateWithLifecycle()
    val selectedPlaylistTracks by viewModel.selectedPlaylistTracks.collectAsStateWithLifecycle()
    val allLibraryTracks by viewModel.allLibraryTracks.collectAsStateWithLifecycle()
    val eqPresets by viewModel.eqPresets.collectAsStateWithLifecycle()
    val eqState by viewModel.eqState.collectAsStateWithLifecycle()

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.importAudioFiles(uris)
            }
        }
    )

    val launchAudioPicker = {
        audioPickerLauncher.launch(arrayOf("audio/*"))
    }

    val activePlaylistName = playlists.find { it.id == activePlaylistId }?.name ?: ""

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian)
            .statusBarsPadding()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val isExpanded = maxWidth >= 760.dp

            if (isExpanded) {
                // Expanded Tablet / Landscape Studio Layout
                var rightPaneIsEq by remember { mutableStateOf(false) }

                Column(modifier = Modifier.fillMaxSize()) {
                    StudioBrandBar(
                        rightPaneIsEq = rightPaneIsEq,
                        onSelectRightPane = { rightPaneIsEq = it }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        VisualizerPlayerScreen(
                            playback = playback,
                            spectrum = spectrum,
                            conwayState = conwayState,
                            conwayMode = conwayMode,
                            isConwayRunning = isConwayRunning,
                            activePlaylistName = activePlaylistName,
                            onSelectConwayMode = viewModel::setConwayMode,
                            onToggleConwayRunning = viewModel::toggleConwayRunning,
                            onStepConwayOnce = viewModel::stepConwayOnce,
                            onClearConwayGrid = viewModel::clearConwayGrid,
                            onSeedConwayPattern = viewModel::seedConwayPattern,
                            onPaintConwayCell = viewModel::paintConwayCell,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSeekTo = viewModel::seekTo,
                            onPrevious = viewModel::skipToPrevious,
                            onNext = viewModel::skipToNext,
                            onToggleShuffle = viewModel::toggleShuffle,
                            onCycleLoopMode = viewModel::cycleLoopMode,
                            onImportAudioClick = launchAudioPicker,
                            modifier = Modifier
                                .weight(1.15f)
                                .fillMaxHeight()
                        )

                        Box(
                            modifier = Modifier
                                .weight(0.85f)
                                .fillMaxHeight()
                        ) {
                            if (rightPaneIsEq) {
                                EqualizerScreen(
                                    eqState = eqState,
                                    presets = eqPresets,
                                    onToggleEnabled = viewModel::toggleEqEnabled,
                                    onBandGainChange = viewModel::setEqBandGain,
                                    onPreampChange = viewModel::setEqPreamp,
                                    onApplyPreset = viewModel::applyEqPreset,
                                    onSavePreset = viewModel::saveCustomEqPreset,
                                    onDeletePreset = viewModel::deleteCustomEqPreset
                                )
                            } else {
                                PlaylistsScreen(
                                    playlists = playlists,
                                    selectedPlaylistId = selectedPlaylistId,
                                    selectedPlaylistTracks = selectedPlaylistTracks,
                                    allLibraryTracks = allLibraryTracks,
                                    currentlyPlayingTrackId = playback.currentTrack?.id,
                                    isPlaying = playback.isPlaying,
                                    onSelectPlaylist = viewModel::selectPlaylist,
                                    onCreatePlaylist = viewModel::createPlaylist,
                                    onRenamePlaylist = viewModel::renamePlaylist,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onPlayTrackAt = { idx ->
                                        viewModel.playPlaylistTrack(
                                            selectedPlaylistId,
                                            selectedPlaylistTracks,
                                            idx
                                        )
                                    },
                                    onImportAudioFiles = launchAudioPicker,
                                    onAddTrackToPlaylist = viewModel::addTrackToSelectedPlaylist,
                                    onRemoveTrackFromPlaylist = viewModel::removeTrackFromSelectedPlaylist,
                                    onMoveTrack = viewModel::moveTrackInSelectedPlaylist
                                )
                            }
                        }
                    }
                }
            } else {
                // Compact Handheld Layout with Top Segmented Switcher
                Column(modifier = Modifier.fillMaxSize()) {
                    CompactTopHeader(
                        current = destination,
                        onSelect = viewModel::navigateTo
                    )

                    Crossfade(
                        targetState = destination,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        label = "destination_crossfade"
                    ) { screen ->
                        when (screen) {
                            PlayerDestination.VISUALIZER -> {
                                VisualizerPlayerScreen(
                                    playback = playback,
                                    spectrum = spectrum,
                                    conwayState = conwayState,
                                    conwayMode = conwayMode,
                                    isConwayRunning = isConwayRunning,
                                    activePlaylistName = activePlaylistName,
                                    onSelectConwayMode = viewModel::setConwayMode,
                                    onToggleConwayRunning = viewModel::toggleConwayRunning,
                                    onStepConwayOnce = viewModel::stepConwayOnce,
                                    onClearConwayGrid = viewModel::clearConwayGrid,
                                    onSeedConwayPattern = viewModel::seedConwayPattern,
                                    onPaintConwayCell = viewModel::paintConwayCell,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSeekTo = viewModel::seekTo,
                                    onPrevious = viewModel::skipToPrevious,
                                    onNext = viewModel::skipToNext,
                                    onToggleShuffle = viewModel::toggleShuffle,
                                    onCycleLoopMode = viewModel::cycleLoopMode,
                                    onImportAudioClick = launchAudioPicker
                                )
                            }

                            PlayerDestination.PLAYLISTS -> {
                                PlaylistsScreen(
                                    playlists = playlists,
                                    selectedPlaylistId = selectedPlaylistId,
                                    selectedPlaylistTracks = selectedPlaylistTracks,
                                    allLibraryTracks = allLibraryTracks,
                                    currentlyPlayingTrackId = playback.currentTrack?.id,
                                    isPlaying = playback.isPlaying,
                                    onSelectPlaylist = viewModel::selectPlaylist,
                                    onCreatePlaylist = viewModel::createPlaylist,
                                    onRenamePlaylist = viewModel::renamePlaylist,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onPlayTrackAt = { idx ->
                                        viewModel.playPlaylistTrack(
                                            selectedPlaylistId,
                                            selectedPlaylistTracks,
                                            idx
                                        )
                                    },
                                    onImportAudioFiles = launchAudioPicker,
                                    onAddTrackToPlaylist = viewModel::addTrackToSelectedPlaylist,
                                    onRemoveTrackFromPlaylist = viewModel::removeTrackFromSelectedPlaylist,
                                    onMoveTrack = viewModel::moveTrackInSelectedPlaylist,
                                    onBackToVisualizer = {
                                        viewModel.navigateTo(PlayerDestination.VISUALIZER)
                                    }
                                )
                            }

                            PlayerDestination.EQUALIZER -> {
                                EqualizerScreen(
                                    eqState = eqState,
                                    presets = eqPresets,
                                    onToggleEnabled = viewModel::toggleEqEnabled,
                                    onBandGainChange = viewModel::setEqBandGain,
                                    onPreampChange = viewModel::setEqPreamp,
                                    onApplyPreset = viewModel::applyEqPreset,
                                    onSavePreset = viewModel::saveCustomEqPreset,
                                    onDeletePreset = viewModel::deleteCustomEqPreset,
                                    onBackToVisualizer = {
                                        viewModel.navigateTo(PlayerDestination.VISUALIZER)
                                    }
                                )
                            }
                        }
                    }

                    // Mini-Transport Strip when away from Visualizer
                    if (destination != PlayerDestination.VISUALIZER && playback.currentTrack != null) {
                        MiniTransportStrip(
                            playback = playback,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onNext = viewModel::skipToNext,
                            onOpenVisualizer = {
                                viewModel.navigateTo(PlayerDestination.VISUALIZER)
                            }
                        )
                    }
                }
            }
        }

        // Persistent Bottom Exact Speed & Pitch Console
        SpeedPitchBottomDock(
            speed = playback.speed,
            pitchSemitones = playback.pitchSemitones,
            onSpeedChange = viewModel::setSpeed,
            onPitchChange = viewModel::setPitchSemitones
        )
    }
}

@Composable
private fun CompactTopHeader(
    current: PlayerDestination,
    onSelect: (PlayerDestination) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Brand Badge
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(BioCyan.copy(alpha = 0.22f), ElectricMint.copy(alpha = 0.14f))
                    )
                )
                .border(1.dp, BioCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleSmall,
                color = BioCyan,
                fontWeight = FontWeight.Bold
            )
        }

        // 3-Tab Segmented Control
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(ConsoleSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            TopSegmentTab(
                label = stringResource(R.string.tab_visualizer),
                icon = Icons.Rounded.GraphicEq,
                selected = current == PlayerDestination.VISUALIZER,
                testTag = "tab_visualizer",
                onClick = { onSelect(PlayerDestination.VISUALIZER) },
                modifier = Modifier.weight(1f)
            )
            TopSegmentTab(
                label = stringResource(R.string.tab_playlists),
                icon = Icons.Rounded.LibraryMusic,
                selected = current == PlayerDestination.PLAYLISTS,
                testTag = "tab_playlists",
                onClick = { onSelect(PlayerDestination.PLAYLISTS) },
                modifier = Modifier.weight(1f)
            )
            TopSegmentTab(
                label = stringResource(R.string.tab_equalizer),
                icon = Icons.Rounded.Tune,
                selected = current == PlayerDestination.EQUALIZER,
                testTag = "tab_equalizer",
                onClick = { onSelect(PlayerDestination.EQUALIZER) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StudioBrandBar(
    rightPaneIsEq: Boolean,
    onSelectRightPane: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${stringResource(R.string.app_name)} • Laboratorio Conway",
            style = MaterialTheme.typography.headlineSmall,
            color = BioCyan
        )

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(ConsoleSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TopSegmentTab(
                label = stringResource(R.string.tab_playlists),
                icon = Icons.Rounded.LibraryMusic,
                selected = !rightPaneIsEq,
                testTag = "studio_tab_playlists",
                onClick = { onSelectRightPane(false) }
            )
            TopSegmentTab(
                label = stringResource(R.string.tab_equalizer),
                icon = Icons.Rounded.Tune,
                selected = rightPaneIsEq,
                testTag = "studio_tab_equalizer",
                onClick = { onSelectRightPane(true) }
            )
        }
    }
}

@Composable
private fun TopSegmentTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) ElevatedPanel else VoidObsidian.copy(alpha = 0f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) BioCyan else TextSecondary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) TextPrimary else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MiniTransportStrip(
    playback: PlaybackSnapshot,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenVisualizer: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ConsoleSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenVisualizer)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playback.currentTrack?.title ?: "",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = playback.currentTrack?.artist ?: "",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(BioCyan)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playback.isPlaying) "Pausar" else "Reproducir",
                    tint = VoidObsidian,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onNext,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Siguiente",
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
