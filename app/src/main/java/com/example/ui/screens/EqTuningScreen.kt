package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.dsp.DspChannel
import com.example.dsp.EqBand
import com.example.dsp.EqFilterShape
import com.example.dsp.EqMode
import com.example.dsp.formatFrequency
import com.example.ui.components.VerticalFader
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsolePanel
import com.example.ui.theme.ConsolePanelElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanDim
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.SignalRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * 10-Band Parametric / Graphic Equalizer Console (a/d/s/ & JL Audio TüN combined workflow).
 */
@Composable
fun EqTuningScreen(
    channel: DspChannel,
    selectedBandIndex: Int,
    soloAudition: Boolean,
    onSelectBand: (Int) -> Unit,
    onUpdateBand: (bandIdx: Int, freqHz: Float?, q: Float?, gainDb: Float?, shape: EqFilterShape?, enabled: Boolean?) -> Unit,
    onToggleEqMode: () -> Unit,
    onToggleEqBypass: () -> Unit,
    onResetEq: () -> Unit,
    onSetAllBandsEnabled: (Boolean) -> Unit,
    onReorderBands: () -> Unit,
    onToggleSoloAudition: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeBand = channel.eqBands.getOrNull(selectedBandIndex) ?: channel.eqBands.first()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Action Toolbar (PEQ/GEQ, PASS, RST, ALL ON/OFF, REORDER, SOLO)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolbarChip(
                label = channel.eqMode.label,
                active = channel.eqMode == EqMode.PEQ,
                onClick = onToggleEqMode,
                tag = "eq_mode_btn"
            )
            ToolbarChip(
                label = if (channel.eqBypass) "PASS (ON)" else "PASS",
                active = channel.eqBypass,
                activeColor = SignalRed,
                onClick = onToggleEqBypass,
                tag = "eq_pass_btn"
            )
            ToolbarChip(
                label = "RST / RESET",
                active = false,
                onClick = onResetEq,
                tag = "eq_reset_btn"
            )
            ToolbarChip(
                label = "ALL ON",
                active = channel.eqBands.all { it.enabled },
                activeColor = PhosphorGreen,
                onClick = { onSetAllBandsEnabled(true) },
                tag = "eq_all_on_btn"
            )
            ToolbarChip(
                label = "ALL OFF",
                active = channel.eqBands.none { it.enabled },
                activeColor = SignalRed,
                onClick = { onSetAllBandsEnabled(false) },
                tag = "eq_all_off_btn"
            )
            ToolbarChip(
                label = "REORDER",
                active = false,
                onClick = onReorderBands,
                tag = "eq_reorder_btn"
            )
            ToolbarChip(
                label = if (soloAudition) "SOLO CH ${channel.code}" else "PAIR LISTEN",
                active = soloAudition,
                activeColor = ElectricCyan,
                onClick = onToggleSoloAudition,
                tag = "eq_solo_btn"
            )
        }

        // 2. 10-Band Vertical Fader Bank (No, Fre, Q, Gain, Slider, Green/Red LED)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ConsolePanel)
                .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
                .horizontalScroll(rememberScrollState())
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            channel.eqBands.forEachIndexed { idx, band ->
                EqBandColumn(
                    band = band,
                    isSelected = idx == selectedBandIndex,
                    isBypassed = channel.eqBypass,
                    onSelect = { onSelectBand(idx) },
                    onGainChange = { newGain -> onUpdateBand(idx, null, null, newGain, null, null) },
                    onToggleEnabled = { onUpdateBand(idx, null, null, null, null, !band.enabled) }
                )
            }
        }

        // 3. Selected Band Precision Inspector (Fre Hz, Q-Factor, Gain dB, Shape: Peak / LowShelf / HighShelf)
        SelectedBandInspector(
            band = activeBand,
            isGeqLocked = channel.eqMode == EqMode.GEQ,
            onUpdate = { freq, q, gain, shape, enabled ->
                onUpdateBand(selectedBandIndex, freq, q, gain, shape, enabled)
            }
        )
    }
}

@Composable
private fun EqBandColumn(
    band: EqBand,
    isSelected: Boolean,
    isBypassed: Boolean,
    onSelect: () -> Unit,
    onGainChange: (Float) -> Unit,
    onToggleEnabled: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(56.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) ConsolePanelElevated else ObsidianVoid)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) AmberPrimary else ConsoleBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onSelect)
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .testTag("eq_band_col_${band.index}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = "${band.index}",
            style = MaterialTheme.typography.labelMedium,
            color = if (isSelected) AmberBright else SignalRed,
            fontWeight = FontWeight.Bold
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(ConsolePanel, RoundedCornerShape(4.dp))
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formatFrequency(band.freqHz),
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(ConsolePanel, RoundedCornerShape(4.dp))
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "%.2f".format(band.q),
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyan
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(ConsolePanel, RoundedCornerShape(4.dp))
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            val sign = if (band.gainDb > 0f) "+" else ""
            Text(
                text = "$sign${"%.1f".format(band.gainDb)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (band.gainDb == 0f) TextSecondary else AmberBright
            )
        }

        VerticalFader(
            value = band.gainDb,
            valueRange = -18f..18f,
            onValueChange = onGainChange,
            defaultValue = 0f,
            isCenterZero = true,
            activeColor = if (band.enabled && !isBypassed) SignalRed else TextMuted,
            enabled = band.enabled && !isBypassed,
            width = 40.dp,
            height = 124.dp
        )

        // Green / Red LED Active Toggle (matches a/d/s/ green dots below faders)
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onToggleEnabled)
                .padding(6.dp)
                .testTag("eq_band_led_${band.index}"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(if (band.enabled) PhosphorGreen else SignalRed.copy(alpha = 0.45f))
                    .border(1.dp, ConsoleBorder, CircleShape)
            )
        }
    }
}

@Composable
private fun SelectedBandInspector(
    band: EqBand,
    isGeqLocked: Boolean,
    onUpdate: (freqHz: Float?, q: Float?, gainDb: Float?, shape: EqFilterShape?, enabled: Boolean?) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ConsolePanel)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ปรับละเอียด Band #${band.index}",
                style = MaterialTheme.typography.titleSmall,
                color = AmberBright
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EqFilterShape.entries.forEach { shape ->
                    val active = band.shape == shape
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (active) ElectricCyanDim else ObsidianVoid)
                            .border(1.dp, if (active) ElectricCyan else ConsoleBorder, RoundedCornerShape(6.dp))
                            .clickable { onUpdate(null, null, null, shape, null) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = shape.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) ElectricCyan else TextSecondary
                        )
                    }
                }
            }
        }

        // Frequency Logarithmic Slider + Steppers
        val freqNorm = (ln(band.freqHz.coerceIn(20f, 20000f) / 20.0) / ln(20000.0 / 20.0)).toFloat()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("FREQ", style = MaterialTheme.typography.labelMedium, color = TextSecondary, modifier = Modifier.width(44.dp))
            IconButton(
                onClick = { onUpdate((band.freqHz * 0.95f).coerceAtLeast(16f), null, null, null, null) },
                enabled = !isGeqLocked
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease frequency", tint = TextPrimary)
            }
            Slider(
                value = freqNorm,
                onValueChange = { frac ->
                    val nextFreq = (20.0 * (20000.0 / 20.0).pow(frac.toDouble())).toFloat()
                    onUpdate(nextFreq, null, null, null, null)
                },
                enabled = !isGeqLocked,
                colors = SliderDefaults.colors(thumbColor = AmberPrimary, activeTrackColor = AmberPrimary),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onUpdate((band.freqHz * 1.05f).coerceAtMost(20000f), null, null, null, null) },
                enabled = !isGeqLocked
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase frequency", tint = TextPrimary)
            }
            Text(
                text = "${formatFrequency(band.freqHz)} Hz",
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                modifier = Modifier.width(68.dp)
            )
        }

        // Q-Factor Slider + Steppers
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Q", style = MaterialTheme.typography.labelMedium, color = TextSecondary, modifier = Modifier.width(44.dp))
            IconButton(
                onClick = { onUpdate(null, (band.q - 0.1f).coerceAtLeast(0.4f), null, null, null) },
                enabled = !isGeqLocked
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease Q", tint = TextPrimary)
            }
            Slider(
                value = band.q,
                onValueChange = { nextQ ->
                    onUpdate(null, (nextQ * 100f).roundToInt() / 100f, null, null, null)
                },
                valueRange = 0.4f..16f,
                enabled = !isGeqLocked,
                colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onUpdate(null, (band.q + 0.1f).coerceAtMost(16f), null, null, null) },
                enabled = !isGeqLocked
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase Q", tint = TextPrimary)
            }
            Text(
                text = "%.2f".format(band.q),
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan,
                modifier = Modifier.width(68.dp)
            )
        }

        // Gain Slider + Steppers + Zero Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("GAIN", style = MaterialTheme.typography.labelMedium, color = TextSecondary, modifier = Modifier.width(44.dp))
            IconButton(onClick = { onUpdate(null, null, (band.gainDb - 0.5f).coerceAtLeast(-18f), null, null) }) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease Gain", tint = TextPrimary)
            }
            Slider(
                value = band.gainDb,
                onValueChange = { nextG ->
                    onUpdate(null, null, (nextG * 10f).roundToInt() / 10f, null, null)
                },
                valueRange = -18f..18f,
                colors = SliderDefaults.colors(thumbColor = PhosphorGreen, activeTrackColor = PhosphorGreen),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onUpdate(null, null, (band.gainDb + 0.5f).coerceAtMost(18f), null, null) }) {
                Icon(Icons.Default.Add, contentDescription = "Increase Gain", tint = TextPrimary)
            }
            OutlinedButton(
                onClick = { onUpdate(null, null, 0f, null, null) },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberBright),
                modifier = Modifier.width(68.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${if (band.gainDb > 0f) "+" else ""}${"%.1f".format(band.gainDb)}dB",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
fun ToolbarChip(
    label: String,
    active: Boolean,
    activeColor: androidx.compose.ui.graphics.Color = AmberPrimary,
    onClick: () -> Unit,
    tag: String = ""
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) activeColor.copy(alpha = 0.2f) else ConsolePanelElevated)
            .border(1.dp, if (active) activeColor else ConsoleBorder, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .then(if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) activeColor else TextPrimary,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
        )
    }
}
