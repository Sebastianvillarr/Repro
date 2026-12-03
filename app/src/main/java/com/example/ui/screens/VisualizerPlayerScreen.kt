package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioSpectrumFrame
import com.example.audio.LoopMode
import com.example.audio.PlaybackSnapshot
import com.example.conway.ConwayMode
import com.example.conway.ConwayPattern
import com.example.conway.ConwayRenderState
import com.example.ui.components.ConwayVisualizerViewport
import com.example.ui.theme.BioCyan
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ElectricMint
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.PulseMagenta
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import java.util.Locale

@Composable
fun VisualizerPlayerScreen(
    playback: PlaybackSnapshot,
    spectrum: AudioSpectrumFrame,
    conwayState: ConwayRenderState,
    conwayMode: ConwayMode,
    isConwayRunning: Boolean,
    activePlaylistName: String,
    onSelectConwayMode: (ConwayMode) -> Unit,
    onToggleConwayRunning: () -> Unit,
    onStepConwayOnce: () -> Unit,
    onClearConwayGrid: () -> Unit,
    onSeedConwayPattern: (ConwayPattern) -> Unit,
    onPaintConwayCell: (Int, Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleLoopMode: () -> Unit,
    onImportAudioClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Conway Audio-Reactive Visualizer (takes flexible available height)
        ConwayVisualizerViewport(
            conwayState = conwayState,
            spectrum = spectrum,
            mode = conwayMode,
            isSimRunning = isConwayRunning,
            isAudioPlaying = playback.isPlaying,
            onSelectMode = onSelectConwayMode,
            onToggleSimRunning = onToggleConwayRunning,
            onStepOnce = onStepConwayOnce,
            onClearGrid = onClearConwayGrid,
            onSeedPattern = onSeedConwayPattern,
            onPaintCell = onPaintConwayCell,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        // Track Metadata & Quick Audio Import Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ConsoleSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playback.currentTrack?.title ?: stringResource(R.string.no_track_selected),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = playback.currentTrack?.artist ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (activePlaylistName.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ElevatedPanel)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = activePlaylistName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BioCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Import audio button
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(ElevatedPanel)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                        .clickable(onClick = onImportAudioClick)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("player_import_audio_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_import_audio),
                        tint = ElectricMint,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Audio",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }
            }

            // Timeline Scrubber
            val durationMs = playback.durationMs.coerceAtLeast(1L)
            var isScrubbing by remember { mutableStateOf(false) }
            var scrubFraction by remember { mutableFloatStateOf(0f) }
            val currentFraction = if (isScrubbing) {
                scrubFraction
            } else {
                (playback.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Slider(
                    value = currentFraction,
                    onValueChange = { f ->
                        isScrubbing = true
                        scrubFraction = f
                    },
                    onValueChangeFinished = {
                        onSeekTo((scrubFraction * durationMs).toLong())
                        isScrubbing = false
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = BioCyan,
                        activeTrackColor = BioCyan,
                        inactiveTrackColor = ElevatedPanel
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .testTag("playback_seek_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val displayPos = if (isScrubbing) (scrubFraction * durationMs).toLong() else playback.positionMs
                    Text(
                        text = formatDurationMs(displayPos),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = formatDurationMs(playback.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            // Standard Audio Transport Controls (Shuffle, Prev, Play/Pause, Next, Loop)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Shuffle
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("shuffle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.action_shuffle),
                        tint = if (playback.shuffleEnabled) ElectricMint else TextMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Previous
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("previous_track_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.action_previous),
                        tint = TextPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Play / Pause Hero Button
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(BioCyan, ElectricMint)
                            )
                        )
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("play_pause_button")
                        .semantics {
                            contentDescription = if (playback.isPlaying) "Pausar" else "Reproducir"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playback.isPlaying) stringResource(R.string.action_pause) else stringResource(R.string.action_play),
                        tint = VoidObsidian,
                        modifier = Modifier.size(32.dp)
                    )
                }

                // Next
                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("next_track_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.action_next),
                        tint = TextPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Loop Mode (OFF -> ALL -> ONE)
                val loopLabel = when (playback.loopMode) {
                    LoopMode.OFF -> stringResource(R.string.loop_off)
                    LoopMode.ALL -> stringResource(R.string.loop_all)
                    LoopMode.ONE -> stringResource(R.string.loop_one)
                }
                val loopColor = when (playback.loopMode) {
                    LoopMode.OFF -> TextMuted
                    LoopMode.ALL -> BioCyan
                    LoopMode.ONE -> PulseMagenta
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onCycleLoopMode)
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("loop_mode_button")
                        .semantics { contentDescription = loopLabel },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (playback.loopMode == LoopMode.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = loopLabel,
                        tint = loopColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = when (playback.loopMode) {
                            LoopMode.OFF -> "Off"
                            LoopMode.ALL -> "Lista"
                            LoopMode.ONE -> "1x"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = loopColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", min, sec)
}
