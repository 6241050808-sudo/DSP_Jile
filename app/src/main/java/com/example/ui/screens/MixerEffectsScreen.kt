package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.dsp.AudioTelemetry
import com.example.dsp.DspChannel
import com.example.dsp.MasterEffects
import com.example.ui.components.SegmentedLedMeter
import com.example.ui.components.VerticalFader
import com.example.ui.theme.LocalDspPalette
import kotlin.math.roundToInt

/**
 * Clean 2.1 Output Trim (L / R / SUB level, mute, 0/180 phase, live meters) +
 * Real-Time Dynamics Compressor & Spatial FX (8-channel mixer removed).
 */
@Composable
fun MixerEffectsScreen(
    channels: List<DspChannel>,
    selectedChannelId: Int,
    effects: MasterEffects,
    telemetry: AudioTelemetry,
    onSelectChannel: (Int) -> Unit,
    onUpdateChannelOutput: (channelId: Int, levelDb: Float?, muted: Boolean?) -> Unit,
    onTogglePhase: (channelId: Int, inverted: Boolean) -> Unit,
    onUpdateEffects: ((MasterEffects) -> MasterEffects) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDspPalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Clean 2.1 Output Trim (L, R, SUB)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "2.1 OUTPUT TRIM (L • R • SUB)",
                style = MaterialTheme.typography.titleSmall,
                color = palette.primaryBright
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                channels.forEach { ch ->
                    val isSel = ch.id == selectedChannelId
                    val chColor = palette.channelColors.getOrElse(ch.id) { palette.primary }
                    val level = telemetry.channelLevels.getOrElse(ch.id) { 0f }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSel) palette.panelElevated else palette.background)
                            .border(1.dp, if (isSel) chColor else palette.border, RoundedCornerShape(8.dp))
                            .clickable { onSelectChannel(ch.id) }
                            .padding(8.dp)
                            .testTag("output_21_${ch.code}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "${ch.code} ${ch.shortName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSel) chColor else palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (ch.delay.phaseInverted) palette.danger.copy(alpha = 0.22f) else palette.panel)
                                .clickable { onTogglePhase(ch.id, !ch.delay.phaseInverted) }
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (ch.delay.phaseInverted) "180°" else "0°",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ch.delay.phaseInverted) palette.danger else palette.tertiary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VerticalFader(
                                value = ch.levelDb,
                                valueRange = -60f..6f,
                                onValueChange = { nextDb -> onUpdateChannelOutput(ch.id, nextDb, null) },
                                defaultValue = 0f,
                                isCenterZero = false,
                                activeColor = if (ch.muted) palette.textMuted else chColor,
                                enabled = !ch.muted,
                                width = 40.dp,
                                height = 110.dp
                            )
                            SegmentedLedMeter(
                                level = level,
                                segments = 12,
                                isVertical = true,
                                modifier = Modifier
                                    .width(10.dp)
                                    .height(100.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (ch.muted) palette.danger else palette.primaryDim)
                                .clickable { onUpdateChannelOutput(ch.id, null, !ch.muted) }
                                .padding(vertical = 5.dp)
                                .testTag("output_mute_${ch.code}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (ch.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (ch.muted) "Unmute ${ch.shortName}" else "Mute ${ch.shortName}",
                                tint = if (ch.muted) palette.textPrimary else palette.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Text(
                            text = if (ch.muted) "MUTE" else "${"%.1f".format(ch.levelDb)}dB",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ch.muted) palette.danger else palette.primaryBright,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 2. Real-Time Dynamics (Compressor / Limiter & Dynamic Bass)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("DYNAMICS & COMPRESSOR (Real-Time)", style = MaterialTheme.typography.titleSmall, color = palette.primaryBright)
                    Text(
                        text = "Gain Reduction: -${"%.1f".format(telemetry.gainReductionDb)} dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary
                    )
                }
                Switch(
                    checked = effects.compressorEnabled,
                    onCheckedChange = { enabled -> onUpdateEffects { it.copy(compressorEnabled = enabled) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = palette.background, checkedTrackColor = palette.secondary),
                    modifier = Modifier.testTag("compressor_switch")
                )
            }

            EffectSliderRow(
                label = "Dynamic Bass",
                valueText = "+${"%.1f".format(effects.dynamicBassDb)} dB",
                value = effects.dynamicBassDb,
                range = 0f..12f,
                accent = palette.primary,
                onValueChange = { v -> onUpdateEffects { it.copy(dynamicBassDb = (v * 10f).roundToInt() / 10f) } }
            )
            EffectSliderRow(
                label = "Threshold",
                valueText = "${effects.compThresholdDb.roundToInt()} dB",
                value = effects.compThresholdDb,
                range = -30f..0f,
                accent = palette.tertiary,
                enabled = effects.compressorEnabled,
                onValueChange = { v -> onUpdateEffects { it.copy(compThresholdDb = v.roundToInt().toFloat()) } }
            )
            EffectSliderRow(
                label = "Ratio",
                valueText = "${"%.1f".format(effects.compRatio)}:1",
                value = effects.compRatio,
                range = 1f..10f,
                accent = palette.tertiary,
                enabled = effects.compressorEnabled,
                onValueChange = { v -> onUpdateEffects { it.copy(compRatio = (v * 10f).roundToInt() / 10f) } }
            )
            EffectSliderRow(
                label = "At.Time (Attack)",
                valueText = "${effects.attackMs} ms",
                value = effects.attackMs.toFloat(),
                range = 1f..200f,
                accent = palette.secondary,
                enabled = effects.compressorEnabled,
                onValueChange = { v -> onUpdateEffects { it.copy(attackMs = v.roundToInt()) } }
            )
            EffectSliderRow(
                label = "Re.Time (Release)",
                valueText = "${effects.releaseMs} ms",
                value = effects.releaseMs.toFloat(),
                range = 20f..800f,
                accent = palette.secondary,
                enabled = effects.compressorEnabled,
                onValueChange = { v -> onUpdateEffects { it.copy(releaseMs = v.roundToInt()) } }
            )
        }

        // 3. Real-Time Spatial & Reverb Effects
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("REAL-TIME SPATIAL & REVERB FX", style = MaterialTheme.typography.titleSmall, color = palette.tertiary)
                Switch(
                    checked = effects.reverbEnabled,
                    onCheckedChange = { enabled -> onUpdateEffects { it.copy(reverbEnabled = enabled) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = palette.background, checkedTrackColor = palette.tertiary),
                    modifier = Modifier.testTag("reverb_switch")
                )
            }

            EffectSliderRow(
                label = "Reverb Mix",
                valueText = "${(effects.reverbMix * 100).roundToInt()}%",
                value = effects.reverbMix,
                range = 0f..0.75f,
                accent = palette.tertiary,
                enabled = effects.reverbEnabled,
                onValueChange = { v -> onUpdateEffects { it.copy(reverbMix = v) } }
            )
            EffectSliderRow(
                label = "Room Size",
                valueText = "${(effects.reverbRoomSize * 100).roundToInt()}%",
                value = effects.reverbRoomSize,
                range = 0.1f..0.95f,
                accent = palette.tertiary,
                enabled = effects.reverbEnabled,
                onValueChange = { v -> onUpdateEffects { it.copy(reverbRoomSize = v) } }
            )
            EffectSliderRow(
                label = "Stereo Width",
                valueText = "${"%.2f".format(effects.stereoWidth)}x",
                value = effects.stereoWidth,
                range = 0f..2f,
                accent = palette.primary,
                onValueChange = { v -> onUpdateEffects { it.copy(stereoWidth = (v * 20f).roundToInt() / 20f) } }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Loudness Contour", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                    Text("ชดเชยย่านเบสอัตโนมัติเมื่อเปิดเสียงเบา", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
                Switch(
                    checked = effects.loudnessContour,
                    onCheckedChange = { enabled -> onUpdateEffects { it.copy(loudnessContour = enabled) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = palette.background, checkedTrackColor = palette.primary)
                )
            }
        }
    }
}

@Composable
private fun EffectSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalDspPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) palette.textSecondary else palette.textMuted,
            modifier = Modifier.width(105.dp)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            enabled = enabled,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) accent else palette.textMuted,
            modifier = Modifier.width(56.dp)
        )
    }
}
