package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.EqualizerAudioProcessor
import com.example.data.EqPresetEntity
import com.example.ui.EqualizerUiState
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
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(
    eqState: EqualizerUiState,
    presets: List<EqPresetEntity>,
    onToggleEnabled: () -> Unit,
    onBandGainChange: (Int, Float) -> Unit,
    onPreampChange: (Float) -> Unit,
    onApplyPreset: (EqPresetEntity) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (Long) -> Unit,
    onBackToVisualizer: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (onBackToVisualizer != null) {
        BackHandler(onBack = onBackToVisualizer)
    }

    var showSaveDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header: EQ Title, Power Switch & Save Preset
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ConsoleSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = if (eqState.enabled) BioCyan else TextMuted,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.eq_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(ElevatedPanel)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                        .clickable {
                            presetName = ""
                            showSaveDialog = true
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("eq_save_preset_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = stringResource(R.string.eq_save_preset),
                        tint = ElectricMint,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Guardar",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }

                Switch(
                    checked = eqState.enabled,
                    onCheckedChange = { onToggleEnabled() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidObsidian,
                        checkedTrackColor = BioCyan,
                        uncheckedThumbColor = TextMuted,
                        uncheckedTrackColor = ElevatedPanel
                    ),
                    modifier = Modifier.testTag("eq_enable_switch")
                )
            }
        }

        // Preset Selector Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { preset ->
                val selected = eqState.activePresetId == preset.id
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) BioCyan.copy(alpha = 0.16f) else ElevatedPanel)
                        .border(
                            width = 1.dp,
                            color = if (selected) BioCyan else HairlineBorder,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onApplyPreset(preset) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("eq_preset_${preset.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = preset.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) BioCyan else TextSecondary
                    )
                    if (!preset.isBuiltIn) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Eliminar preset",
                            tint = TextMuted,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { onDeletePreset(preset.id) }
                        )
                    }
                }
            }
        }

        // Real-time Frequency Response Curve Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(VoidObsidian)
                .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                .padding(10.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val midY = h / 2f

                // 0 dB centerline and +/-6 dB guides
                drawLine(
                    color = HairlineBorder,
                    start = Offset(0f, midY),
                    end = Offset(w, midY),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = HairlineBorder.copy(alpha = 0.4f),
                    start = Offset(0f, h * 0.25f),
                    end = Offset(w, h * 0.25f),
                    strokeWidth = 0.8.dp.toPx()
                )
                drawLine(
                    color = HairlineBorder.copy(alpha = 0.4f),
                    start = Offset(0f, h * 0.75f),
                    end = Offset(w, h * 0.75f),
                    strokeWidth = 0.8.dp.toPx()
                )

                val points = eqState.bandsDb.mapIndexed { idx, db ->
                    val x = (idx + 0.5f) / 5f * w
                    val effectiveDb = if (eqState.enabled) db else 0f
                    val norm = (effectiveDb / EqualizerAudioProcessor.MAX_DB).coerceIn(-1f, 1f)
                    val y = midY - norm * (h * 0.42f)
                    Offset(x, y)
                }

                val curvePath = Path().apply {
                    moveTo(0f, points.first().y)
                    lineTo(points.first().x, points.first().y)
                    for (i in 0 until points.size - 1) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val ctrlX = (p0.x + p1.x) / 2f
                        cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                    }
                    lineTo(w, points.last().y)
                }

                val fillPath = Path().apply {
                    addPath(curvePath)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }

                val activeColor = if (eqState.enabled) BioCyan else TextMuted
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            activeColor.copy(alpha = 0.28f),
                            Color.Transparent
                        )
                    )
                )
                drawPath(
                    path = curvePath,
                    color = activeColor,
                    style = Stroke(width = 2.4.dp.toPx())
                )

                points.forEach { pt ->
                    drawCircle(
                        color = if (eqState.enabled) ElectricMint else TextMuted,
                        radius = 4.5.dp.toPx(),
                        center = pt
                    )
                }
            }
        }

        // 5-Band Vertical Fader Console
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(ConsoleSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            EqualizerAudioProcessor.BAND_LABELS.forEachIndexed { idx, freqLabel ->
                val gainDb = eqState.bandsDb.getOrElse(idx) { 0f }
                val accent = when (idx) {
                    0 -> PulseMagenta
                    4 -> ElectricMint
                    else -> BioCyan
                }
                EqVerticalFader(
                    label = freqLabel,
                    gainDb = gainDb,
                    enabled = eqState.enabled,
                    accentColor = accent,
                    testTag = "eq_band_slider_$idx",
                    onGainChange = { newDb ->
                        val snapped = ((newDb / 0.5f).roundToInt() * 0.5f).coerceIn(-12f, 12f)
                        onBandGainChange(idx, snapped)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Master Preamp Gain Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ConsoleSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.eq_preamp),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Slider(
                value = eqState.preampDb,
                onValueChange = { raw ->
                    val snapped = ((raw / 0.5f).roundToInt() * 0.5f).coerceIn(-6f, 6f)
                    onPreampChange(snapped)
                },
                valueRange = -6f..6f,
                colors = SliderDefaults.colors(
                    thumbColor = ElectricMint,
                    activeTrackColor = ElectricMint,
                    inactiveTrackColor = ElevatedPanel
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .testTag("eq_preamp_slider")
            )
            val preampSign = if (eqState.preampDb > 0.05f) "+" else ""
            Text(
                text = "$preampSign${String.format(Locale.US, "%.1f", eqState.preampDb)} dB",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricMint,
                modifier = Modifier.width(64.dp)
            )
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = ConsoleSurface,
            title = { Text(stringResource(R.string.eq_save_preset), color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    singleLine = true,
                    placeholder = {
                        Text(stringResource(R.string.eq_preset_name_hint), color = TextMuted)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BioCyan,
                        unfocusedBorderColor = HairlineBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSavePreset(presetName)
                        showSaveDialog = false
                    }
                ) {
                    Text(stringResource(R.string.confirm), color = BioCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text(stringResource(R.string.cancel), color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun EqVerticalFader(
    label: String,
    gainDb: Float,
    enabled: Boolean,
    accentColor: Color,
    testTag: String,
    onGainChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var heightPx by remember { mutableFloatStateOf(1f) }
    val minDb = EqualizerAudioProcessor.MIN_DB
    val maxDb = EqualizerAudioProcessor.MAX_DB
    val fraction = ((gainDb - minDb) / (maxDb - minDb)).coerceIn(0f, 1f)
    val sign = if (gainDb > 0.05f) "+" else ""

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "$sign${String.format(Locale.US, "%.1f", gainDb)}",
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) accentColor else TextMuted,
            fontWeight = FontWeight.Bold
        )

        Box(
            modifier = Modifier
                .width(42.dp)
                .weight(1f)
                .testTag(testTag)
                .onSizeChanged { heightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(enabled) {
                    detectTapGestures(
                        onDoubleTap = { onGainChange(0f) },
                        onTap = { offset ->
                            val ratio = 1f - (offset.y / heightPx).coerceIn(0f, 1f)
                            onGainChange(minDb + ratio * (maxDb - minDb))
                        }
                    )
                }
                .pointerInput(enabled) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val ratio = 1f - (change.position.y / heightPx).coerceIn(0f, 1f)
                        onGainChange(minDb + ratio * (maxDb - minDb))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackW = 8.dp.toPx()
                val cx = size.width / 2f
                val corner = CornerRadius(trackW / 2f, trackW / 2f)

                drawRoundRect(
                    color = ElevatedPanel,
                    topLeft = Offset(cx - trackW / 2f, 0f),
                    size = Size(trackW, size.height),
                    cornerRadius = corner
                )

                // Center 0dB line
                val midY = size.height / 2f
                drawLine(
                    color = HairlineBorder,
                    start = Offset(cx - 12.dp.toPx(), midY),
                    end = Offset(cx + 12.dp.toPx(), midY),
                    strokeWidth = 1.5.dp.toPx()
                )

                val thumbY = size.height * (1f - fraction)
                val topFill = minOf(midY, thumbY)
                val fillH = kotlin.math.abs(thumbY - midY)
                val active = if (enabled) accentColor else TextMuted

                if (fillH > 1f) {
                    drawRoundRect(
                        color = active.copy(alpha = 0.8f),
                        topLeft = Offset(cx - trackW / 2f, topFill),
                        size = Size(trackW, fillH),
                        cornerRadius = corner
                    )
                }

                drawCircle(
                    color = active.copy(alpha = 0.25f),
                    radius = 12.dp.toPx(),
                    center = Offset(cx, thumbY)
                )
                drawCircle(
                    color = TextPrimary,
                    radius = 7.dp.toPx(),
                    center = Offset(cx, thumbY)
                )
                drawCircle(
                    color = active,
                    radius = 4.dp.toPx(),
                    center = Offset(cx, thumbY)
                )
            }
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}
