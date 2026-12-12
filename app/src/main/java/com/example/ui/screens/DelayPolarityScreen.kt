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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.dsp.DelayUnit
import com.example.dsp.DspChannel
import com.example.ui.theme.LocalDspPalette
import kotlin.math.roundToInt

/**
 * 2.1 Time Alignment (Delay) & Phase Polarity Screen with L / R / SUB Stage Visualization.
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
    val palette = LocalDspPalette.current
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.background
                ),
                modifier = Modifier.testTag("auto_time_align_btn")
            ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                Text("Auto Delay 2.1", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }

        // 2. 2.1 Sound Stage Diagram + Selected Channel Delay Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Stage21Diagram(
                channels = channels,
                selectedChannelId = selectedChannelId,
                modifier = Modifier
                    .weight(0.9f)
                    .height(216.dp)
            )

            // Active Channel Fine Controls
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.panel)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${active.code}: ${active.shortName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.primaryBright,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "ระยะห่าง: ${active.delay.distanceCm.roundToInt()} cm (${"%.1f".format(active.delay.distanceCm / 2.54f)} in)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Slider(
                    value = active.delay.distanceCm,
                    onValueChange = { cm -> onUpdateDelay(active.id, cm.roundToInt().toFloat(), null, null) },
                    valueRange = 0f..350f,
                    colors = SliderDefaults.colors(thumbColor = palette.secondary, activeTrackColor = palette.secondary)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Delay เพิ่ม: ${"%.2f".format(active.delay.additionalDelayMs)} ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.tertiary
                    )
                    Row {
                        IconButton(onClick = {
                            onUpdateDelay(active.id, null, (active.delay.additionalDelayMs - 0.05f).coerceAtLeast(0f), null)
                        }) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease delay", tint = palette.textPrimary)
                        }
                        IconButton(onClick = {
                            onUpdateDelay(active.id, null, (active.delay.additionalDelayMs + 0.05f).coerceAtMost(25f), null)
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "Increase delay", tint = palette.textPrimary)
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
                        color = palette.primaryBright,
                        fontWeight = FontWeight.Bold
                    )
                    val inv = active.delay.phaseInverted
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (inv) palette.danger.copy(alpha = 0.22f) else palette.secondary.copy(alpha = 0.18f))
                            .border(1.dp, if (inv) palette.danger else palette.secondary, RoundedCornerShape(6.dp))
                            .clickable { onUpdateDelay(active.id, null, null, !inv) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("phase_toggle_active")
                    ) {
                        Text(
                            text = if (inv) "Phase 180° (-)" else "Phase 0° (+)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (inv) palette.danger else palette.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 3. 2.1 Delay / Polarity Matrix (L / R / SUB)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "2.1 DELAY / POLARITY MATRIX (L • R • SUB)",
                style = MaterialTheme.typography.titleSmall,
                color = palette.primaryBright
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("CH", style = MaterialTheme.typography.labelSmall, color = palette.textMuted, modifier = Modifier.width(80.dp))
                Text("Dist", style = MaterialTheme.typography.labelSmall, color = palette.textMuted, modifier = Modifier.weight(1f))
                Text("Add ms", style = MaterialTheme.typography.labelSmall, color = palette.textMuted, modifier = Modifier.weight(1f))
                Text("Total (${delayUnit.label})", style = MaterialTheme.typography.labelSmall, color = palette.primaryBright, modifier = Modifier.weight(1f))
                Text("Phase", style = MaterialTheme.typography.labelSmall, color = palette.textMuted, modifier = Modifier.width(56.dp))
            }

            channels.forEach { ch ->
                val isSel = ch.id == selectedChannelId
                val chColor = palette.channelColors.getOrElse(ch.id) { palette.primary }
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
                        .background(if (isSel) palette.panelElevated else palette.background)
                        .border(1.dp, if (isSel) chColor else palette.border, RoundedCornerShape(7.dp))
                        .clickable { onSelectChannel(ch.id) }
                        .padding(horizontal = 8.dp, vertical = 9.dp)
                        .testTag("delay_row_${ch.code}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${ch.code} ${ch.shortName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSel) chColor else palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(80.dp)
                    )
                    Text(
                        text = "${ch.delay.distanceCm.roundToInt()} cm",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${"%.2f".format(ch.delay.additionalDelayMs)} ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${"%.2f".format(totalVal)} $unitSuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primaryBright,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (ch.delay.phaseInverted) palette.danger.copy(alpha = 0.22f) else palette.primaryDim)
                            .clickable { onUpdateDelay(ch.id, null, null, !ch.delay.phaseInverted) }
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (ch.delay.phaseInverted) "180° -" else "0° +",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ch.delay.phaseInverted) palette.danger else palette.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Stage21Diagram(
    channels: List<DspChannel>,
    selectedChannelId: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalDspPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.background)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .padding(8.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f

            // Listening room / cabin frame
            val padX = w * 0.1f
            val padY = h * 0.08f
            val boxW = w - padX * 2f
            val boxH = h - padY * 2f

            drawRoundRect(
                color = palette.surface,
                topLeft = Offset(padX, padY),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
            )
            drawRoundRect(
                color = palette.border,
                topLeft = Offset(padX, padY),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Sweet-spot listener position
            val listenerPos = Offset(cx, padY + boxH * 0.52f)
            drawCircle(
                color = palette.primary.copy(alpha = 0.16f),
                radius = 24.dp.toPx(),
                center = listenerPos
            )
            drawCircle(
                color = palette.primaryBright,
                radius = 7.dp.toPx(),
                center = listenerPos
            )

            // 2.1 Speaker nodes: 0 = Left (Top-Left), 1 = Right (Top-Right), 2 = Subwoofer (Bottom-Center)
            val speakerPositions = listOf(
                Offset(padX + boxW * 0.18f, padY + boxH * 0.16f), // L
                Offset(padX + boxW * 0.82f, padY + boxH * 0.16f), // R
                Offset(cx, padY + boxH * 0.86f)                   // SUB
            )

            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            speakerPositions.forEachIndexed { idx, pos ->
                val ch = channels.getOrNull(idx)
                val isSel = idx == selectedChannelId
                val chColor = when {
                    ch?.muted == true -> palette.danger
                    else -> palette.channelColors.getOrElse(idx) { palette.primary }
                }

                // Sound path line to sweet spot
                drawLine(
                    color = if (isSel) chColor else chColor.copy(alpha = 0.35f),
                    start = pos,
                    end = listenerPos,
                    strokeWidth = if (isSel) 2.2.dp.toPx() else 1.dp.toPx(),
                    pathEffect = if (isSel) null else dash
                )

                if (idx == 2) {
                    // Subwoofer enclosure box
                    drawRoundRect(
                        color = if (isSel) chColor.copy(alpha = 0.25f) else palette.panel,
                        topLeft = Offset(pos.x - 18.dp.toPx(), pos.y - 10.dp.toPx()),
                        size = Size(36.dp.toPx(), 20.dp.toPx()),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                    drawRoundRect(
                        color = chColor,
                        topLeft = Offset(pos.x - 18.dp.toPx(), pos.y - 10.dp.toPx()),
                        size = Size(36.dp.toPx(), 20.dp.toPx()),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                        style = Stroke(width = if (isSel) 2.dp.toPx() else 1.2.dp.toPx())
                    )
                } else {
                    // L / R main speaker circle
                    drawCircle(
                        color = if (isSel) chColor.copy(alpha = 0.28f) else Color.Transparent,
                        radius = 15.dp.toPx(),
                        center = pos
                    )
                    drawCircle(
                        color = chColor,
                        radius = 8.dp.toPx(),
                        center = pos
                    )
                }
            }
        }

        // Clean Labels for L, R, SUB
        val lCh = channels.getOrNull(0)
        val rCh = channels.getOrNull(1)
        val sCh = channels.getOrNull(2)
        Text(
            text = "L ${"%.1f".format(lCh?.delay?.totalDelayMs ?: 0f)}ms",
            style = MaterialTheme.typography.labelSmall,
            color = palette.channelColors[0],
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
        )
        Text(
            text = "R ${"%.1f".format(rCh?.delay?.totalDelayMs ?: 0f)}ms",
            style = MaterialTheme.typography.labelSmall,
            color = palette.channelColors[1],
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
        )
        Text(
            text = "SUB ${"%.1f".format(sCh?.delay?.totalDelayMs ?: 0f)}ms",
            style = MaterialTheme.typography.labelSmall,
            color = palette.channelColors[2],
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomCenter).padding(2.dp)
        )
    }
}
