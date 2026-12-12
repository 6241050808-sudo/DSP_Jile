package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.dsp.DelayUnit
import com.example.dsp.DspChannel
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ChannelPairColors
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsolePanel
import com.example.ui.theme.ConsolePanelElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.SignalRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

/**
 * Time Alignment (Delay) & Phase Polarity Screen with interactive top-down Car Cabin Stage View.
 */
@Composable
fun DelayPolarityScreen(
    channels: List<DspChannel>,
    selectedChannelId: Int,
    delayUnit: DelayUnit,
    onSelectChannel: (Int) -> Unit,
    onSelectDelayUnit: (DelayUnit) -> Unit,
    onUpdateDelay: (channelId: Int, distanceCm: Float?, additionalDelayMs: Float?, phaseInverted: Boolean?) -> Unit,
    onAutoCalculateAlignment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = channels.getOrElse(selectedChannelId) { channels.first() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Unit Toggle (MS / CM / INCH) & Auto Time Alignment Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DelayUnit.entries.forEach { unit ->
                    ToolbarChip(
                        label = unit.label,
                        active = delayUnit == unit,
                        onClick = { onSelectDelayUnit(unit) },
                        tag = "delay_unit_${unit.name.lowercase()}"
                    )
                }
            }
            Button(
                onClick = onAutoCalculateAlignment,
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = ObsidianVoid),
                modifier = Modifier.testTag("auto_time_align_btn")
            ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                Text("คำนวณ Auto Delay", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }

        // 2. Car Cabin Top-Down Visualization + Selected Channel Delay Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CarCabinDiagram(
                channels = channels,
                selectedChannelId = selectedChannelId,
                modifier = Modifier
                    .weight(0.95f)
                    .height(210.dp)
            )

            // Active Channel Fine Controls
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ConsolePanel)
                    .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "CH ${active.code}: ${active.shortName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = AmberBright
                )
                Text(
                    text = "ระยะห่าง: ${active.delay.distanceCm.roundToInt()} cm (${"%.1f".format(active.delay.distanceCm / 2.54f)} in)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Slider(
                    value = active.delay.distanceCm,
                    onValueChange = { cm -> onUpdateDelay(active.id, cm.roundToInt().toFloat(), null, null) },
                    valueRange = 0f..350f,
                    colors = SliderDefaults.colors(thumbColor = PhosphorGreen, activeTrackColor = PhosphorGreen)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Delay เพิ่ม: ${"%.2f".format(active.delay.additionalDelayMs)} ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Row {
                        IconButton(onClick = {
                            onUpdateDelay(active.id, null, (active.delay.additionalDelayMs - 0.05f).coerceAtLeast(0f), null)
                        }) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease delay", tint = TextPrimary)
                        }
                        IconButton(onClick = {
                            onUpdateDelay(active.id, null, (active.delay.additionalDelayMs + 0.05f).coerceAtMost(25f), null)
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "Increase delay", tint = TextPrimary)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "รวม: ${"%.2f".format(active.delay.totalDelayMs)} ms",
                        style = MaterialTheme.typography.labelLarge,
                        color = AmberBright,
                        fontWeight = FontWeight.Bold
                    )
                    val inv = active.delay.phaseInverted
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (inv) SignalRed.copy(alpha = 0.22f) else PhosphorGreen.copy(alpha = 0.18f))
                            .border(1.dp, if (inv) SignalRed else PhosphorGreen, RoundedCornerShape(6.dp))
                            .clickable { onUpdateDelay(active.id, null, null, !inv) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("phase_toggle_active")
                    ) {
                        Text(
                            text = if (inv) "Phase 180° (-)" else "Phase 0° (+)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (inv) SignalRed else PhosphorGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 3. 8-Channel Delay / Polarity Matrix (matching JL Audio TüN DELAY / POLARITY table)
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
                text = "DELAY / POLARITY MATRIX",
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
                Text("Dist", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.weight(1f))
                Text("Add ms", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.weight(1f))
                Text("Total (${delayUnit.label})", style = MaterialTheme.typography.labelSmall, color = AmberBright, modifier = Modifier.weight(1f))
                Text("Phase", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(56.dp))
            }

            channels.forEach { ch ->
                val isSel = ch.id == selectedChannelId
                val pairColor = ChannelPairColors[ch.pairIndex]
                val totalVal = ch.delay.distanceInUnit(delayUnit)
                val unitSuffix = when (delayUnit) {
                    DelayUnit.MS -> "ms"
                    DelayUnit.CM -> "cm"
                    DelayUnit.INCH -> "in"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isSel) ConsolePanelElevated else ObsidianVoid)
                        .border(1.dp, if (isSel) pairColor else ConsoleBorder, RoundedCornerShape(7.dp))
                        .clickable { onSelectChannel(ch.id) }
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                        .testTag("delay_row_${ch.code}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${ch.code} ${ch.shortName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSel) pairColor else TextPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(68.dp)
                    )
                    Text(
                        text = "${ch.delay.distanceCm.roundToInt()} cm",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${"%.2f".format(ch.delay.additionalDelayMs)} ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${"%.2f".format(totalVal)} $unitSuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberBright,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (ch.delay.phaseInverted) SignalRed.copy(alpha = 0.22f) else AmberDim)
                            .clickable { onUpdateDelay(ch.id, null, null, !ch.delay.phaseInverted) }
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (ch.delay.phaseInverted) "180° -" else "0° +",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ch.delay.phaseInverted) SignalRed else PhosphorGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CarCabinDiagram(
    channels: List<DspChannel>,
    selectedChannelId: Int,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianVoid)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
            .padding(8.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f

            // Car body chassis outline
            val carW = w * 0.64f
            val carH = h * 0.88f
            val left = cx - carW * 0.5f
            val top = h * 0.06f

            drawRoundRect(
                color = Color(0xFF1A222C),
                topLeft = Offset(left, top),
                size = Size(carW, carH),
                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx())
            )
            drawRoundRect(
                color = ConsoleBorder,
                topLeft = Offset(left, top),
                size = Size(carW, carH),
                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                style = Stroke(width = 1.6.dp.toPx())
            )

            // Windshield & Driver seat target
            drawRoundRect(
                color = Color(0xFF0E141B),
                topLeft = Offset(left + carW * 0.14f, top + carH * 0.14f),
                size = Size(carW * 0.72f, carH * 0.14f),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )

            val driverPos = Offset(cx + carW * 0.17f, top + carH * 0.44f) // Right-hand drive Thailand!
            drawCircle(
                color = AmberPrimary.copy(alpha = 0.2f),
                radius = 18.dp.toPx(),
                center = driverPos
            )
            drawCircle(
                color = AmberBright,
                radius = 6.dp.toPx(),
                center = driverPos
            )

            // 8 Speaker positions around cabin
            val positions = listOf(
                Offset(left + 10.dp.toPx(), top + carH * 0.16f),           // A Front L
                Offset(left + carW - 10.dp.toPx(), top + carH * 0.16f),    // B Front R
                Offset(left + 6.dp.toPx(), top + carH * 0.38f),            // C Mid L
                Offset(left + carW - 6.dp.toPx(), top + carH * 0.38f),     // D Mid R
                Offset(left + 8.dp.toPx(), top + carH * 0.65f),            // E Rear L
                Offset(left + carW - 8.dp.toPx(), top + carH * 0.65f),     // F Rear R
                Offset(cx - carW * 0.22f, top + carH * 0.88f),             // G Sub L
                Offset(cx + carW * 0.22f, top + carH * 0.88f)              // H Sub R
            )

            positions.forEachIndexed { idx, pos ->
                val ch = channels.getOrNull(idx)
                val isSel = idx == selectedChannelId
                val color = when {
                    ch?.muted == true -> SignalRed
                    isSel -> PhosphorGreen
                    else -> ElectricCyan
                }

                // Wave line toward driver listening spot
                if (isSel) {
                    drawLine(
                        color = PhosphorGreen.copy(alpha = 0.7f),
                        start = pos,
                        end = driverPos,
                        strokeWidth = 1.6.dp.toPx()
                    )
                }

                drawCircle(
                    color = if (isSel) color.copy(alpha = 0.32f) else Color.Transparent,
                    radius = 13.dp.toPx(),
                    center = pos
                )
                drawCircle(
                    color = color,
                    radius = 6.5.dp.toPx(),
                    center = pos
                )
            }
        }
        Text(
            text = "RHD STAGE",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
