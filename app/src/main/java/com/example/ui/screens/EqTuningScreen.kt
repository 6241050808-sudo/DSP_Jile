package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.dsp.DspChannel
import com.example.dsp.EqBand
import com.example.dsp.EqFilterShape
import com.example.dsp.EqMode
import com.example.dsp.formatFrequency
import com.example.ui.components.VerticalFader
import com.example.ui.theme.LocalDspPalette
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * 10-Band Parametric / Graphic Equalizer Console (2.1 L / R / SUB).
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
    val palette = LocalDspPalette.current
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
                activeColor = palette.danger,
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
                activeColor = palette.secondary,
                onClick = { onSetAllBandsEnabled(true) },
                tag = "eq_all_on_btn"
            )
            ToolbarChip(
                label = "ALL OFF",
                active = channel.eqBands.none { it.enabled },
                activeColor = palette.danger,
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
                label = if (soloAudition) "SOLO ${channel.code}" else "2.1 LISTEN",
                active = soloAudition,
                activeColor = palette.tertiary,
                onClick = onToggleSoloAudition,
                tag = "eq_solo_btn"
            )
        }

        // 2. 10-Band Vertical Fader Bank (No, Fre, Q, Gain, Slider, Green/Red LED)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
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

        // 3. Selected Band Precision Inspector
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
    val palette = LocalDspPalette.current
    Column(
        modifier = Modifier
            .width(56.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) palette.panelElevated else palette.background)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) palette.primary else palette.border,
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
            color = if (isSelected) palette.primaryBright else palette.danger,
            fontWeight = FontWeight.Bold
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.panel, RoundedCornerShape(4.dp))
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formatFrequency(band.freqHz),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textPrimary
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.panel, RoundedCornerShape(4.dp))
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "%.2f".format(band.q),
                style = MaterialTheme.typography.labelSmall,
                color = palette.tertiary
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.panel, RoundedCornerShape(4.dp))
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            val sign = if (band.gainDb > 0f) "+" else ""
            Text(
                text = "$sign${"%.1f".format(band.gainDb)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (band.gainDb == 0f) palette.textSecondary else palette.primaryBright
            )
        }

        VerticalFader(
            value = band.gainDb,
            valueRange = -18f..18f,
            onValueChange = onGainChange,
            defaultValue = 0f,
            isCenterZero = true,
            activeColor = if (band.enabled && !isBypassed) palette.danger else palette.textMuted,
            enabled = band.enabled && !isBypassed,
            width = 40.dp,
            height = 124.dp
        )

        // Green / Red LED Active Toggle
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
                    .background(if (band.enabled) palette.secondary else palette.danger.copy(alpha = 0.45f))
                    .border(1.dp, palette.border, CircleShape)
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
    val palette = LocalDspPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.panel)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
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
                color = palette.primaryBright
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EqFilterShape.entries.forEach { shape ->
                    val active = band.shape == shape
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (active) palette.tertiaryDim else palette.background)
                            .border(1.dp, if (active) palette.tertiary else palette.border, RoundedCornerShape(6.dp))
                            .clickable { onUpdate(null, null, null, shape, null) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = shape.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) palette.tertiary else palette.textSecondary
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
            Text("FREQ", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary, modifier = Modifier.width(44.dp))
            IconButton(
                onClick = { onUpdate((band.freqHz * 0.95f).coerceAtLeast(16f), null, null, null, null) },
                enabled = !isGeqLocked
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease frequency", tint = palette.textPrimary)
            }
            Slider(
                value = freqNorm,
                onValueChange = { frac ->
                    val nextFreq = (20.0 * (20000.0 / 20.0).pow(frac.toDouble())).toFloat()
                    onUpdate(nextFreq, null, null, null, null)
                },
                enabled = !isGeqLocked,
                colors = SliderDefaults.colors(thumbColor = palette.primary, activeTrackColor = palette.primary),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onUpdate((band.freqHz * 1.05f).coerceAtMost(20000f), null, null, null, null) },
                enabled = !isGeqLocked
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase frequency", tint = palette.textPrimary)
            }
            Text(
                text = "${formatFrequency(band.freqHz)} Hz",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                modifier = Modifier.width(68.dp)
            )
        }

        // Q-Factor Slider + Steppers
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Q", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary, modifier = Modifier.width(44.dp))
            IconButton(
                onClick = { onUpdate(null, (band.q - 0.1f).coerceAtLeast(0.4f), null, null, null) },
                enabled = !isGeqLocked
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease Q", tint = palette.textPrimary)
            }
            Slider(
                value = band.q,
                onValueChange = { nextQ ->
                    onUpdate(null, (nextQ * 100f).roundToInt() / 100f, null, null, null)
                },
                valueRange = 0.4f..16f,
                enabled = !isGeqLocked,
                colors = SliderDefaults.colors(thumbColor = palette.tertiary, activeTrackColor = palette.tertiary),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onUpdate(null, (band.q + 0.1f).coerceAtMost(16f), null, null, null) },
                enabled = !isGeqLocked
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase Q", tint = palette.textPrimary)
            }
            Text(
                text = "%.2f".format(band.q),
                style = MaterialTheme.typography.labelMedium,
                color = palette.tertiary,
                modifier = Modifier.width(68.dp)
            )
        }

        // Gain Slider + Steppers + Zero Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("GAIN", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary, modifier = Modifier.width(44.dp))
            IconButton(onClick = { onUpdate(null, null, (band.gainDb - 0.5f).coerceAtLeast(-18f), null, null) }) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease Gain", tint = palette.textPrimary)
            }
            Slider(
                value = band.gainDb,
                onValueChange = { nextG ->
                    onUpdate(null, null, (nextG * 10f).roundToInt() / 10f, null, null)
                },
                valueRange = -18f..18f,
                colors = SliderDefaults.colors(thumbColor = palette.secondary, activeTrackColor = palette.secondary),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onUpdate(null, null, (band.gainDb + 0.5f).coerceAtMost(18f), null, null) }) {
                Icon(Icons.Default.Add, contentDescription = "Increase Gain", tint = palette.textPrimary)
            }
            OutlinedButton(
                onClick = { onUpdate(null, null, 0f, null, null) },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.primaryBright),
                modifier = Modifier.width(68.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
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
    activeColor: Color = LocalDspPalette.current.primary,
    onClick: () -> Unit,
    tag: String = ""
) {
    val palette = LocalDspPalette.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) activeColor.copy(alpha = 0.2f) else palette.panelElevated)
            .border(1.dp, if (active) activeColor else palette.border, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .then(if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) activeColor else palette.textPrimary,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
        )
    }
}
