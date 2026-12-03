package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioSpectrumFrame
import com.example.conway.ConwayMode
import com.example.conway.ConwayPattern
import com.example.conway.ConwayRenderState
import com.example.ui.theme.BioCyan
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.ElectricMint
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.PulseMagenta
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian

@Composable
fun ConwayVisualizerViewport(
    conwayState: ConwayRenderState,
    spectrum: AudioSpectrumFrame,
    mode: ConwayMode,
    isSimRunning: Boolean,
    isAudioPlaying: Boolean,
    onSelectMode: (ConwayMode) -> Unit,
    onToggleSimRunning: () -> Unit,
    onStepOnce: () -> Unit,
    onClearGrid: () -> Unit,
    onSeedPattern: (ConwayPattern) -> Unit,
    onPaintCell: (col: Int, row: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var patternMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Main Conway Grid + Live Audio Spectrum Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true)
                .clip(RoundedCornerShape(18.dp))
                .background(VoidObsidian)
                .border(
                    width = 1.dp,
                    color = if (spectrum.beatIntensity > 0.6f && isAudioPlaying) {
                        PulseMagenta.copy(alpha = 0.65f)
                    } else {
                        HairlineBorder
                    },
                    shape = RoundedCornerShape(18.dp)
                )
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("conway_canvas")
                    .pointerInput(conwayState.cols, conwayState.rows) {
                        detectTapGestures { offset ->
                            val col = ((offset.x / size.width) * conwayState.cols)
                                .toInt()
                                .coerceIn(0, conwayState.cols - 1)
                            val row = ((offset.y / size.height) * conwayState.rows)
                                .toInt()
                                .coerceIn(0, conwayState.rows - 1)
                            onPaintCell(col, row)
                        }
                    }
                    .pointerInput(conwayState.cols, conwayState.rows) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val col = ((change.position.x / size.width) * conwayState.cols)
                                .toInt()
                                .coerceIn(0, conwayState.cols - 1)
                            val row = ((change.position.y / size.height) * conwayState.rows)
                                .toInt()
                                .coerceIn(0, conwayState.rows - 1)
                            onPaintCell(col, row)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val cols = conwayState.cols
                val rows = conwayState.rows
                val cellW = w / cols
                val cellH = h / rows

                // 1. Subtle radial bass glow behind grid
                val glowAlpha = if (isAudioPlaying) (0.08f + spectrum.bass * 0.24f) else 0.05f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            PulseMagenta.copy(alpha = glowAlpha),
                            BioCyan.copy(alpha = glowAlpha * 0.45f),
                            VoidObsidian
                        ),
                        center = Offset(w * 0.5f, h * 0.48f),
                        radius = maxOf(w, h) * 0.65f
                    )
                )

                // 2. Subtle grid lines
                val gridLineColor = HairlineBorder.copy(alpha = 0.16f)
                for (c in 1 until cols) {
                    val x = c * cellW
                    drawLine(gridLineColor, Offset(x, 0f), Offset(x, h), strokeWidth = 0.7f)
                }
                for (r in 1 until rows) {
                    val y = r * cellH
                    drawLine(gridLineColor, Offset(0f, y), Offset(w, y), strokeWidth = 0.7f)
                }

                // 3. Conway living cells & phosphor trails
                val ages = conwayState.ages
                val trails = conwayState.trails
                val zones = conwayState.zones
                val padX = cellW * 0.14f
                val padY = cellH * 0.14f
                val rectW = (cellW - padX * 2f).coerceAtLeast(1.5f)
                val rectH = (cellH - padY * 2f).coerceAtLeast(1.5f)
                val cellCorner = CornerRadius(minOf(rectW, rectH) * 0.25f)

                val beatBoost = if (isAudioPlaying) spectrum.beatIntensity * 0.28f else 0f

                for (r in 0 until rows) {
                    val rowOffset = r * cols
                    val topY = r * cellH + padY
                    for (c in 0 until cols) {
                        val idx = rowOffset + c
                        val age = ages[idx]
                        val trail = trails[idx]
                        if (age == 0 && trail <= 0.02f) continue

                        val baseColor = when (zones[idx].toInt()) {
                            0 -> PulseMagenta
                            2 -> ElectricMint
                            else -> BioCyan
                        }
                        val leftX = c * cellW + padX

                        if (age > 0) {
                            val newbornGlow = if (age == 1) 1.0f else (0.92f - (age * 0.015f)).coerceAtLeast(0.55f)
                            val alpha = (newbornGlow + beatBoost).coerceIn(0f, 1f)
                            if (age == 1) {
                                // Newborn flash halo
                                drawRoundRect(
                                    color = baseColor.copy(alpha = 0.35f),
                                    topLeft = Offset(leftX - padX * 0.6f, topY - padY * 0.6f),
                                    size = Size(rectW + padX * 1.2f, rectH + padY * 1.2f),
                                    cornerRadius = cellCorner
                                )
                            }
                            drawRoundRect(
                                color = baseColor.copy(alpha = alpha),
                                topLeft = Offset(leftX, topY),
                                size = Size(rectW, rectH),
                                cornerRadius = cellCorner
                            )
                        } else {
                            // Phosphor afterglow trail
                            drawRoundRect(
                                color = baseColor.copy(alpha = (trail * 0.36f).coerceIn(0f, 0.45f)),
                                topLeft = Offset(leftX, topY),
                                size = Size(rectW, rectH),
                                cornerRadius = cellCorner
                            )
                        }
                    }
                }

                // 4. Bottom-edge translucent FFT spectrum bars & oscilloscope waveform
                val bands = spectrum.bands
                if (bands.isNotEmpty() && isAudioPlaying) {
                    val barW = w / bands.size
                    val maxSpecH = h * 0.18f
                    bands.forEachIndexed { idx, amp ->
                        val bh = (amp * maxSpecH).coerceAtLeast(2.dp.toPx())
                        val barColor = when {
                            idx < 6 -> PulseMagenta
                            idx < 15 -> BioCyan
                            else -> ElectricMint
                        }
                        drawRoundRect(
                            color = barColor.copy(alpha = 0.32f + amp * 0.28f),
                            topLeft = Offset(idx * barW + 2.dp.toPx(), h - bh),
                            size = Size((barW - 4.dp.toPx()).coerceAtLeast(2f), bh),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }
                }

                val waveform = spectrum.waveform
                if (waveform.size > 1 && isAudioPlaying) {
                    val wavePath = Path()
                    val stepX = w / (waveform.size - 1)
                    val centerY = h * 0.90f
                    val ampScale = h * 0.075f
                    waveform.forEachIndexed { i, sample ->
                        val wx = i * stepX
                        val wy = centerY + sample * ampScale
                        if (i == 0) wavePath.moveTo(wx, wy) else wavePath.lineTo(wx, wy)
                    }
                    drawPath(
                        path = wavePath,
                        color = Color.White.copy(alpha = 0.35f),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
            }

            // Top Telemetry HUD + Grid Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Telemetry pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(DeepSlate.copy(alpha = 0.78f))
                        .border(1.dp, HairlineBorder.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Live Beat LED
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (isAudioPlaying && spectrum.beatIntensity > 0.45f) {
                                    PulseMagenta
                                } else if (isAudioPlaying) {
                                    ElectricMint
                                } else {
                                    TextMuted
                                }
                            )
                    )
                    Text(
                        text = "${stringResource(R.string.conway_gen_prefix)} ${conwayState.generation}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BioCyan
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = "${stringResource(R.string.conway_cells_prefix)} ${conwayState.liveCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }

                // Quick Grid Actions (Pause Sim, Step, Seed Pattern, Clear)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(DeepSlate.copy(alpha = 0.78f))
                        .border(1.dp, HairlineBorder.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    HudMiniButton(
                        icon = if (isSimRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isSimRunning) stringResource(R.string.conway_pause_sim) else stringResource(R.string.conway_resume_sim),
                        tint = if (isSimRunning) BioCyan else TextSecondary,
                        testTag = "conway_toggle_sim",
                        onClick = onToggleSimRunning
                    )
                    if (!isSimRunning) {
                        HudMiniButton(
                            icon = Icons.Rounded.SkipNext,
                            contentDescription = "Avanzar 1 generación",
                            tint = ElectricMint,
                            testTag = "conway_step_once",
                            onClick = onStepOnce
                        )
                    }
                    Box {
                        HudMiniButton(
                            icon = Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.conway_seed),
                            tint = ElectricMint,
                            testTag = "conway_seed_menu",
                            onClick = { patternMenuExpanded = true }
                        )
                        DropdownMenu(
                            expanded = patternMenuExpanded,
                            onDismissRequest = { patternMenuExpanded = false },
                            containerColor = ConsoleSurface
                        ) {
                            ConwayPattern.entries.forEach { pattern ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = pattern.displayName,
                                            color = TextPrimary,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    },
                                    onClick = {
                                        patternMenuExpanded = false
                                        onSeedPattern(pattern)
                                    }
                                )
                            }
                        }
                    }
                    HudMiniButton(
                        icon = Icons.Rounded.DeleteSweep,
                        contentDescription = stringResource(R.string.conway_clear),
                        tint = TextSecondary,
                        testTag = "conway_clear_grid",
                        onClick = onClearGrid
                    )
                }
            }

            // Bottom hint pill when paused
            if (!isAudioPlaying) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(DeepSlate.copy(alpha = 0.72f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Toca la grilla para sembrar células • Pulsa Play para reaccionar al audio",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Conway Reactive Mode Selector Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ConwayMode.entries.forEach { item ->
                val selected = item == mode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) BioCyan.copy(alpha = 0.16f) else ElevatedPanel)
                        .border(
                            width = 1.dp,
                            color = if (selected) BioCyan else HairlineBorder,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectMode(item) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("conway_mode_${item.name.lowercase()}")
                ) {
                    Text(
                        text = item.labelResName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) BioCyan else TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun HudMiniButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}
