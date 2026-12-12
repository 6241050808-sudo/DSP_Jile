package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.dsp.DspChannel
import com.example.dsp.FilterSlope
import com.example.dsp.FilterType
import com.example.dsp.formatFrequency
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ChannelPairColors
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsolePanel
import com.example.ui.theme.ConsolePanelElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.ln
import kotlin.math.pow

/**
 * Crossover tuning module combining a/d/s/ HP/LP Filter Controls (Butterworth, L-R, Bessel, 6..48dB/Oct)
 * with JL Audio TüN 8-Channel Crossover Matrix overview.
 */
@Composable
fun CrossoverScreen(
    activeChannel: DspChannel,
    allChannels: List<DspChannel>,
    onSelectChannel: (Int) -> Unit,
    onUpdateCrossover: (
        channelId: Int,
        hpFreqHz: Float?,
        hpType: FilterType?,
        hpSlope: FilterSlope?,
        lpFreqHz: Float?,
        lpType: FilterType?,
        lpSlope: FilterSlope?
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Active Channel HPF & LPF Precision Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CrossoverFilterCard(
                title = "HP Filter (ตัดความถี่ต่ำ)",
                accent = PhosphorGreen,
                freqHz = activeChannel.crossover.hpFreqHz,
                type = activeChannel.crossover.hpType,
                slope = activeChannel.crossover.hpSlope,
                onFreqChange = { onUpdateCrossover(activeChannel.id, it, null, null, null, null, null) },
                onTypeChange = { onUpdateCrossover(activeChannel.id, null, it, null, null, null, null) },
                onSlopeChange = { onUpdateCrossover(activeChannel.id, null, null, it, null, null, null) },
                modifier = Modifier.weight(1f)
            )
            CrossoverFilterCard(
                title = "LP Filter (ตัดความถี่สูง)",
                accent = ElectricCyan,
                freqHz = activeChannel.crossover.lpFreqHz,
                type = activeChannel.crossover.lpType,
                slope = activeChannel.crossover.lpSlope,
                onFreqChange = { onUpdateCrossover(activeChannel.id, null, null, null, it, null, null) },
                onTypeChange = { onUpdateCrossover(activeChannel.id, null, null, null, null, it, null) },
                onSlopeChange = { onUpdateCrossover(activeChannel.id, null, null, null, null, null, it) },
                modifier = Modifier.weight(1f)
            )
        }

        // 2. Quick Crossover Presets for Active Channel
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolbarChip(
                label = "Tweeter (2.5kHz HP)",
                active = false,
                onClick = {
                    onUpdateCrossover(
                        activeChannel.id,
                        2500f, FilterType.LINKWITZ_RILEY, FilterSlope.DB_12,
                        20000f, FilterType.BUTTERWORTH, FilterSlope.OFF
                    )
                }
            )
            ToolbarChip(
                label = "Midrange (80-3.5k)",
                active = false,
                onClick = {
                    onUpdateCrossover(
                        activeChannel.id,
                        80f, FilterType.BUTTERWORTH, FilterSlope.DB_18,
                        3500f, FilterType.LINKWITZ_RILEY, FilterSlope.DB_12
                    )
                }
            )
            ToolbarChip(
                label = "Subwoofer (28-80Hz)",
                active = false,
                onClick = {
                    onUpdateCrossover(
                        activeChannel.id,
                        28f, FilterType.BUTTERWORTH, FilterSlope.DB_24,
                        80f, FilterType.LINKWITZ_RILEY, FilterSlope.DB_24
                    )
                }
            )
        }

        // 3. 8-Channel Crossover Matrix (JL Audio TüN style)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ConsolePanel)
                .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "CROSSOVERS MATRIX (แตะแชนแนลเพื่อปรับแต่ง)",
                style = MaterialTheme.typography.titleSmall,
                color = AmberBright
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("CH", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(68.dp))
                Text("High-Pass Filter", style = MaterialTheme.typography.labelSmall, color = PhosphorGreen, modifier = Modifier.weight(1f))
                Text("Low-Pass Filter", style = MaterialTheme.typography.labelSmall, color = ElectricCyan, modifier = Modifier.weight(1f))
            }

            allChannels.forEach { ch ->
                val isSel = ch.id == activeChannel.id
                val pairColor = ChannelPairColors[ch.pairIndex]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isSel) ConsolePanelElevated else ObsidianVoid)
                        .border(1.dp, if (isSel) pairColor else ConsoleBorder, RoundedCornerShape(7.dp))
                        .clickable { onSelectChannel(ch.id) }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("xover_row_${ch.code}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${ch.code} ${ch.shortName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSel) pairColor else TextPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(68.dp)
                    )
                    Text(
                        text = if (ch.crossover.hpSlope == FilterSlope.OFF) "OFF"
                        else "${formatFrequency(ch.crossover.hpFreqHz)}Hz • ${ch.crossover.hpSlope.label} ${ch.crossover.hpType.shortName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ch.crossover.hpSlope == FilterSlope.OFF) TextMuted else PhosphorGreen,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (ch.crossover.lpSlope == FilterSlope.OFF) "OFF"
                        else "${formatFrequency(ch.crossover.lpFreqHz)}Hz • ${ch.crossover.lpSlope.label} ${ch.crossover.lpType.shortName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ch.crossover.lpSlope == FilterSlope.OFF) TextMuted else ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CrossoverFilterCard(
    title: String,
    accent: Color,
    freqHz: Float,
    type: FilterType,
    slope: FilterSlope,
    onFreqChange: (Float) -> Unit,
    onTypeChange: (FilterType) -> Unit,
    onSlopeChange: (FilterSlope) -> Unit,
    modifier: Modifier = Modifier
) {
    var showTypeMenu by remember { mutableStateOf(false) }
    var showSlopeMenu by remember { mutableStateOf(false) }
    val freqNorm = (ln(freqHz.coerceIn(16f, 20000f) / 16.0) / ln(20000.0 / 16.0)).toFloat()

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ConsolePanel)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = accent)

        // Frequency display + stepper
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { onFreqChange((freqHz * 0.92f).coerceAtLeast(16f)) }) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease crossover frequency", tint = TextPrimary)
            }
            Text(
                text = "${formatFrequency(freqHz)} Hz",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = { onFreqChange((freqHz * 1.08f).coerceAtMost(20000f)) }) {
                Icon(Icons.Default.Add, contentDescription = "Increase crossover frequency", tint = TextPrimary)
            }
        }

        Slider(
            value = freqNorm,
            onValueChange = { f ->
                val next = (16.0 * (20000.0 / 16.0).pow(f.toDouble())).toFloat()
                onFreqChange(next)
            },
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )

        // Filter Type Dropdown (Butterworth / Linkwitz-Riley / Bessel)
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(ObsidianVoid)
                    .border(1.dp, ConsoleBorder, RoundedCornerShape(7.dp))
                    .clickable { showTypeMenu = true }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Type: ${type.displayName}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                Icon(Icons.Default.ArrowDropDown, contentDescription = "Select filter type", tint = TextSecondary)
            }
            DropdownMenu(expanded = showTypeMenu, onDismissRequest = { showTypeMenu = false }) {
                FilterType.entries.forEach { t ->
                    DropdownMenuItem(
                        text = { Text(t.displayName) },
                        onClick = {
                            onTypeChange(t)
                            showTypeMenu = false
                        }
                    )
                }
            }
        }

        // Slope Dropdown (OFF, 6dB/Oct .. 48dB/Oct matching a/d/s/ screenshot)
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(ObsidianVoid)
                    .border(1.dp, ConsoleBorder, RoundedCornerShape(7.dp))
                    .clickable { showSlopeMenu = true }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Slope: ${slope.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (slope == FilterSlope.OFF) TextMuted else accent,
                    fontWeight = FontWeight.Bold
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = "Select filter slope", tint = TextSecondary)
            }
            DropdownMenu(expanded = showSlopeMenu, onDismissRequest = { showSlopeMenu = false }) {
                FilterSlope.entries.forEach { s ->
                    DropdownMenuItem(
                        text = { Text(s.label) },
                        onClick = {
                            onSlopeChange(s)
                            showSlopeMenu = false
                        }
                    )
                }
            }
        }
    }
}
