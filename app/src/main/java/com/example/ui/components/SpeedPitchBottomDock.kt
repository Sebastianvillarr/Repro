package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.LifeBeatAudioEngine
import com.example.ui.theme.BioCyan
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.ElectricMint
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Persistent bottom console featuring two exact precision control bars:
 * 1. Playback Speed (0.25x .. 2.50x in exact 0.05x increments)
 * 2. Playback Pitch (-12.0 st .. +12.0 st in exact 0.5 st increments)
 */
@Composable
fun SpeedPitchBottomDock(
    speed: Float,
    pitchSemitones: Float,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        color = DeepSlate.copy(alpha = 0.96f),
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = HairlineBorder,
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                )
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(ConsoleSurface, DeepSlate)
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Bar 1: Exact Speed Bar
            PrecisionControlBar(
                label = stringResource(R.string.speed_label),
                valueText = String.format(Locale.US, "%.2fx", speed),
                subValueText = "${(speed * 100).roundToInt()}%",
                value = speed,
                min = 0.25f,
                max = 2.50f,
                defaultValue = 1.0f,
                step = 0.05f,
                bidirectional = false,
                accentColor = BioCyan,
                icon = Icons.Rounded.Speed,
                barTestTag = "speed_precision_bar",
                minusTestTag = "speed_minus_button",
                plusTestTag = "speed_plus_button",
                resetTestTag = "speed_reset_button",
                onValueChange = { raw ->
                    val snapped = ((raw / 0.05f).roundToInt() * 0.05f).coerceIn(0.25f, 2.50f)
                    onSpeedChange(snapped)
                }
            )

            // Bar 2: Exact Pitch Bar
            val pitchRatio = LifeBeatAudioEngine.semitonesToMultiplier(pitchSemitones)
            val sign = if (pitchSemitones > 0.01f) "+" else ""
            PrecisionControlBar(
                label = stringResource(R.string.pitch_label),
                valueText = "$sign${String.format(Locale.US, "%.1f", pitchSemitones)} st",
                subValueText = String.format(Locale.US, "%.2fx", pitchRatio),
                value = pitchSemitones,
                min = -12.0f,
                max = 12.0f,
                defaultValue = 0.0f,
                step = 0.5f,
                bidirectional = true,
                accentColor = ElectricMint,
                icon = Icons.Rounded.GraphicEq,
                barTestTag = "pitch_precision_bar",
                minusTestTag = "pitch_minus_button",
                plusTestTag = "pitch_plus_button",
                resetTestTag = "pitch_reset_button",
                onValueChange = { raw ->
                    val snapped = ((raw / 0.5f).roundToInt() * 0.5f).coerceIn(-12.0f, 12.0f)
                    onPitchChange(snapped)
                }
            )
        }
    }
}

@Composable
private fun PrecisionControlBar(
    label: String,
    valueText: String,
    subValueText: String,
    value: Float,
    min: Float,
    max: Float,
    defaultValue: Float,
    step: Float,
    bidirectional: Boolean,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    barTestTag: String,
    minusTestTag: String,
    plusTestTag: String,
    resetTestTag: String,
    onValueChange: (Float) -> Unit
) {
    val isDefault = kotlin.math.abs(value - defaultValue) < 0.001f

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Label + Reset pill
        Row(
            modifier = Modifier
                .width(88.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = { onValueChange(defaultValue) })
                .padding(vertical = 4.dp, horizontal = 4.dp)
                .testTag(resetTestTag)
                .semantics { contentDescription = "Restablecer $label" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDefault) TextSecondary else accentColor,
                modifier = Modifier.size(15.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDefault) TextSecondary else accentColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isDefault) "1:1" else "Reset",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }

        // Fine decrement button
        StepIconButton(
            icon = Icons.Rounded.Remove,
            contentDescription = "Reducir $label",
            testTag = minusTestTag,
            onClick = { onValueChange((value - step).coerceIn(min, max)) }
        )

        // Exact precision track bar
        var barWidthPx by remember { mutableFloatStateOf(1f) }
        val fraction = ((value - min) / (max - min)).coerceIn(0f, 1f)
        val defaultFraction = ((defaultValue - min) / (max - min)).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .testTag(barTestTag)
                .semantics { contentDescription = "$label $valueText" }
                .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(min, max) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / barWidthPx).coerceIn(0f, 1f)
                        onValueChange(min + ratio * (max - min))
                    }
                }
                .pointerInput(min, max) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val ratio = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                        onValueChange(min + ratio * (max - min))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            ) {
                val trackHeight = 8.dp.toPx()
                val cy = size.height / 2f
                val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

                // Background rail
                drawRoundRect(
                    color = ElevatedPanel,
                    topLeft = Offset(0f, cy - trackHeight / 2f),
                    size = Size(size.width, trackHeight),
                    cornerRadius = corner
                )

                // Subtle calibration tick marks (9 ticks)
                val tickCount = 8
                for (i in 0..tickCount) {
                    val tx = size.width * (i.toFloat() / tickCount)
                    val tickH = if (i == tickCount / 2) 10.dp.toPx() else 4.dp.toPx()
                    drawLine(
                        color = HairlineBorder,
                        start = Offset(tx, cy - tickH / 2f),
                        end = Offset(tx, cy + tickH / 2f),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Active fill bar
                val thumbX = size.width * fraction
                val anchorX = if (bidirectional) size.width * defaultFraction else 0f
                val leftX = minOf(anchorX, thumbX)
                val fillW = kotlin.math.abs(thumbX - anchorX)

                if (fillW > 1f) {
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.85f),
                        topLeft = Offset(leftX, cy - trackHeight / 2f),
                        size = Size(fillW, trackHeight),
                        cornerRadius = corner
                    )
                }

                // Default notch marker (1.00x / 0.0 st)
                val defX = size.width * defaultFraction
                drawLine(
                    color = TextPrimary.copy(alpha = 0.7f),
                    start = Offset(defX, cy - 7.dp.toPx()),
                    end = Offset(defX, cy + 7.dp.toPx()),
                    strokeWidth = 1.5.dp.toPx()
                )

                // Precision thumb cap
                drawCircle(
                    color = accentColor.copy(alpha = 0.25f),
                    radius = 11.dp.toPx(),
                    center = Offset(thumbX, cy)
                )
                drawCircle(
                    color = TextPrimary,
                    radius = 6.5.dp.toPx(),
                    center = Offset(thumbX, cy)
                )
                drawCircle(
                    color = accentColor,
                    radius = 3.5.dp.toPx(),
                    center = Offset(thumbX, cy)
                )
            }
        }

        // Fine increment button
        StepIconButton(
            icon = Icons.Rounded.Add,
            contentDescription = "Aumentar $label",
            testTag = plusTestTag,
            onClick = { onValueChange((value + step).coerceIn(min, max)) }
        )

        // Exact numeric readout
        Column(
            modifier = Modifier
                .width(66.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ElevatedPanel)
                .border(1.dp, if (isDefault) HairlineBorder else accentColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = if (isDefault) TextPrimary else accentColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subValueText,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun StepIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(ElevatedPanel)
            .border(1.dp, HairlineBorder, CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = TextPrimary,
            modifier = Modifier.size(16.dp)
        )
    }
}
