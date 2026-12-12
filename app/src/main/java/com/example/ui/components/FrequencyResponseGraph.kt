package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dsp.BiquadMath
import com.example.dsp.DspChannel
import com.example.dsp.FilterSlope
import com.example.dsp.formatFrequency
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsolePanel
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.PhosphorGridGreen
import com.example.ui.theme.SignalRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

private const val MIN_FREQ = 20.0
private const val MAX_FREQ = 20000.0
private const val MIN_DB = -24f
private const val MAX_DB = 18f

/**
 * Interactive log-frequency response & live 32-band RTA spectrum graph.
 * Supports dragging PEQ nodes (1..10) directly on the curve to adjust frequency and gain.
 */
@Composable
fun FrequencyResponseGraph(
    channel: DspChannel,
    selectedBandIndex: Int,
    spectrumBars: FloatArray,
    showRta: Boolean,
    globalBypass: Boolean,
    onSelectBand: (Int) -> Unit,
    onDragBand: (bandIdx: Int, newFreqHz: Float, newGainDb: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val currentChannel by rememberUpdatedState(channel)
    val currentOnSelect by rememberUpdatedState(onSelectBand)
    val currentOnDrag by rememberUpdatedState(onDragBand)
    var draggingBandIdx by remember { mutableStateOf<Int?>(null) }

    val curveSections = remember(channel, globalBypass) {
        if (globalBypass) emptyList() else BiquadMath.buildChannelSections(channel)
    }

    val sampledCurveDb = remember(curveSections) {
        val steps = 140
        FloatArray(steps) { i ->
            val ratio = i.toDouble() / (steps - 1)
            val freq = MIN_FREQ * (MAX_FREQ / MIN_FREQ).pow(ratio)
            BiquadMath.evaluateMagnitudeDb(curveSections, 44100.0, freq)
        }
    }

    val activeBand = channel.eqBands.getOrNull(selectedBandIndex)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianVoid)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
            .padding(8.dp)
            .testTag("frequency_response_graph")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "CH ${channel.code}: ${channel.shortName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = AmberBright,
                    fontWeight = FontWeight.Bold
                )
                if (channel.crossover.hpSlope != FilterSlope.OFF) {
                    Text(
                        text = "HP ${formatFrequency(channel.crossover.hpFreqHz)}Hz ${channel.crossover.hpSlope.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PhosphorGreen
                    )
                }
                if (channel.crossover.lpSlope != FilterSlope.OFF) {
                    Text(
                        text = "LP ${formatFrequency(channel.crossover.lpFreqHz)}Hz ${channel.crossover.lpSlope.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }
            }

            if (activeBand != null) {
                val sign = if (activeBand.gainDb >= 0f) "+" else ""
                Text(
                    text = "B${activeBand.index} ${formatFrequency(activeBand.freqHz)}Hz | Q ${"%.2f".format(activeBand.q)} | $sign${"%.1f".format(activeBand.gainDb)}dB",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    modifier = Modifier
                        .background(ConsolePanel, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .height(175.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val padLeft = 28.dp.toPx()
                            val padRight = 8.dp.toPx()
                            val padTop = 8.dp.toPx()
                            val padBottom = 18.dp.toPx()
                            val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                            val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                            var bestIdx = -1
                            var bestDist = 36.dp.toPx()
                            currentChannel.eqBands.forEachIndexed { idx, band ->
                                val bx = padLeft + freqToFraction(band.freqHz.toDouble()) * plotW
                                val by = padTop + dbToFraction(band.gainDb) * plotH
                                val d = hypot(offset.x - bx, offset.y - by)
                                if (d < bestDist) {
                                    bestDist = d
                                    bestIdx = idx
                                }
                            }
                            if (bestIdx >= 0) {
                                currentOnSelect(bestIdx)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val padLeft = 28.dp.toPx()
                                val padRight = 8.dp.toPx()
                                val padTop = 8.dp.toPx()
                                val padBottom = 18.dp.toPx()
                                val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                                val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                                var bestIdx = -1
                                var bestDist = 42.dp.toPx()
                                currentChannel.eqBands.forEachIndexed { idx, band ->
                                    val bx = padLeft + freqToFraction(band.freqHz.toDouble()) * plotW
                                    val by = padTop + dbToFraction(band.gainDb) * plotH
                                    val d = hypot(offset.x - bx, offset.y - by)
                                    if (d < bestDist) {
                                        bestDist = d
                                        bestIdx = idx
                                    }
                                }
                                if (bestIdx >= 0) {
                                    draggingBandIdx = bestIdx
                                    currentOnSelect(bestIdx)
                                }
                            },
                            onDragEnd = { draggingBandIdx = null },
                            onDragCancel = { draggingBandIdx = null },
                            onDrag = { change, _ ->
                                val idx = draggingBandIdx ?: return@detectDragGestures
                                change.consume()
                                val padLeft = 28.dp.toPx()
                                val padRight = 8.dp.toPx()
                                val padTop = 8.dp.toPx()
                                val padBottom = 18.dp.toPx()
                                val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                                val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                                val xFrac = ((change.position.x - padLeft) / plotW).coerceIn(0f, 1f)
                                val yFrac = ((change.position.y - padTop) / plotH).coerceIn(0f, 1f)

                                val newFreq = fractionToFreq(xFrac).toFloat().coerceIn(20f, 20000f)
                                val newGain = (MAX_DB - yFrac * (MAX_DB - MIN_DB))
                                    .let { (it * 10f).roundToInt() / 10f }
                                    .coerceIn(-18f, 18f)

                                currentOnDrag(idx, newFreq, newGain)
                            }
                        )
                    }
            ) {
                val padLeft = 28.dp.toPx()
                val padRight = 8.dp.toPx()
                val padTop = 8.dp.toPx()
                val padBottom = 18.dp.toPx()
                val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                val gridLabelStyle = TextStyle(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 8.5.sp,
                    color = TextMuted
                )

                // 1. Horizontal dB Grid Lines (+18 to -24)
                val dbSteps = listOf(18f, 12f, 6f, 0f, -6f, -12f, -18f, -24f)
                dbSteps.forEach { db ->
                    val y = padTop + dbToFraction(db) * plotH
                    val isZero = db == 0f
                    drawLine(
                        color = if (isZero) PhosphorGreen.copy(alpha = 0.55f) else PhosphorGridGreen.copy(alpha = 0.45f),
                        start = Offset(padLeft, y),
                        end = Offset(padLeft + plotW, y),
                        strokeWidth = if (isZero) 1.4.dp.toPx() else 0.7.dp.toPx()
                    )
                    if (db.toInt() % 6 == 0) {
                        val txt = if (db > 0) "+${db.toInt()}" else "${db.toInt()}"
                        drawAxisLabel(textMeasurer, txt, Offset(2f, y - 6.dp.toPx()), gridLabelStyle)
                    }
                }

                // 2. Vertical Log Frequency Grid Lines
                val freqGrid = listOf(
                    20.0 to "20", 40.0 to "40", 63.0 to "63", 100.0 to "100",
                    200.0 to "200", 500.0 to "500", 1000.0 to "1k", 2000.0 to "2k",
                    4000.0 to "4k", 8000.0 to "8k", 10000.0 to "10k", 20000.0 to "20k"
                )
                freqGrid.forEach { (freq, label) ->
                    val x = padLeft + freqToFraction(freq) * plotW
                    drawLine(
                        color = PhosphorGridGreen.copy(alpha = 0.45f),
                        start = Offset(x, padTop),
                        end = Offset(x, padTop + plotH),
                        strokeWidth = 0.7.dp.toPx()
                    )
                    if (label != "40" && label != "8k") {
                        drawAxisLabel(textMeasurer, label, Offset(x - 7.dp.toPx(), padTop + plotH + 3.dp.toPx()), gridLabelStyle)
                    }
                }

                // 3. Real-Time 32-Band RTA Spectrum Bars
                if (showRta && spectrumBars.isNotEmpty()) {
                    val barCount = spectrumBars.size
                    val barW = (plotW / barCount) * 0.72f
                    val stepW = plotW / barCount
                    for (b in 0 until barCount) {
                        val level = spectrumBars[b].coerceIn(0f, 1f)
                        if (level > 0.02f) {
                            val barH = level * plotH * 0.85f
                            val x = padLeft + b * stepW + (stepW - barW) * 0.5f
                            val topY = padTop + plotH - barH
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        PhosphorGreen.copy(alpha = 0.36f),
                                        PhosphorGreen.copy(alpha = 0.08f)
                                    ),
                                    startY = topY,
                                    endY = padTop + plotH
                                ),
                                topLeft = Offset(x, topY),
                                size = androidx.compose.ui.geometry.Size(barW, barH)
                            )
                        }
                    }
                }

                // 4. Composite Frequency Response Curve & Filled Area
                val curvePath = Path()
                val fillPath = Path()
                val zeroY = padTop + dbToFraction(0f) * plotH
                val steps = sampledCurveDb.size
                for (i in 0 until steps) {
                    val x = padLeft + (i.toFloat() / (steps - 1)) * plotW
                    val dbClamped = sampledCurveDb[i].coerceIn(MIN_DB, MAX_DB)
                    val y = padTop + dbToFraction(dbClamped) * plotH
                    if (i == 0) {
                        curvePath.moveTo(x, y)
                        fillPath.moveTo(x, zeroY)
                        fillPath.lineTo(x, y)
                    } else {
                        curvePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(padLeft + plotW, zeroY)
                fillPath.close()

                val curveColor = if (globalBypass) TextMuted else AmberPrimary
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            curveColor.copy(alpha = 0.32f),
                            curveColor.copy(alpha = 0.04f)
                        ),
                        startY = padTop,
                        endY = padTop + plotH
                    )
                )
                drawPath(
                    path = curvePath,
                    color = curveColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )

                // 5. HPF / LPF Cutoff Markers ('H' and 'L' like a/d/s/ console)
                if (channel.crossover.hpSlope != FilterSlope.OFF) {
                    val hx = padLeft + freqToFraction(channel.crossover.hpFreqHz.toDouble()) * plotW
                    drawLine(
                        color = PhosphorGreen.copy(alpha = 0.7f),
                        start = Offset(hx, padTop),
                        end = Offset(hx, padTop + plotH),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawAxisLabel(
                        textMeasurer,
                        "H:${formatFrequency(channel.crossover.hpFreqHz)}",
                        Offset((hx + 3.dp.toPx()).coerceAtMost(padLeft + plotW - 44.dp.toPx()), padTop + plotH - 14.dp.toPx()),
                        TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = PhosphorGreen)
                    )
                }
                if (channel.crossover.lpSlope != FilterSlope.OFF) {
                    val lx = padLeft + freqToFraction(channel.crossover.lpFreqHz.toDouble()) * plotW
                    drawLine(
                        color = ElectricCyan.copy(alpha = 0.7f),
                        start = Offset(lx, padTop),
                        end = Offset(lx, padTop + plotH),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawAxisLabel(
                        textMeasurer,
                        "L:${formatFrequency(channel.crossover.lpFreqHz)}",
                        Offset((lx - 40.dp.toPx()).coerceAtLeast(padLeft + 2.dp.toPx()), padTop + plotH - 14.dp.toPx()),
                        TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = ElectricCyan)
                    )
                }

                // 6. Interactive PEQ Band Nodes (1..10)
                channel.eqBands.forEachIndexed { idx, band ->
                    val bx = padLeft + freqToFraction(band.freqHz.toDouble()) * plotW
                    val by = padTop + dbToFraction(band.gainDb.coerceIn(MIN_DB, MAX_DB)) * plotH
                    val isSelected = idx == selectedBandIndex
                    val nodeColor = when {
                        !band.enabled -> TextMuted
                        isSelected -> AmberBright
                        else -> Color(0xFFCBD5E1)
                    }
                    val radius = if (isSelected) 11.dp.toPx() else 8.5.dp.toPx()

                    if (isSelected) {
                        drawCircle(
                            color = AmberPrimary.copy(alpha = 0.35f),
                            radius = radius + 4.dp.toPx(),
                            center = Offset(bx, by)
                        )
                    }
                    drawCircle(
                        color = if (isSelected) AmberPrimary else Color(0xFF283240),
                        radius = radius,
                        center = Offset(bx, by)
                    )
                    drawCircle(
                        color = if (!band.enabled) SignalRed else nodeColor,
                        radius = radius,
                        center = Offset(bx, by),
                        style = Stroke(width = if (isSelected) 2.dp.toPx() else 1.2.dp.toPx())
                    )

                    val numStr = "${band.index}"
                    val numColor = if (isSelected) ObsidianVoid else TextPrimary
                    val xOff = if (band.index >= 10) 5.5.dp.toPx() else 3.dp.toPx()
                    drawAxisLabel(
                        textMeasurer,
                        numStr,
                        Offset(bx - xOff, by - 6.dp.toPx()),
                        TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = numColor)
                    )
                }
            }
        }
    }
}

private fun freqToFraction(freqHz: Double): Float {
    val clamped = freqHz.coerceIn(MIN_FREQ, MAX_FREQ)
    return (ln(clamped / MIN_FREQ) / ln(MAX_FREQ / MIN_FREQ)).toFloat().coerceIn(0f, 1f)
}

private fun fractionToFreq(fraction: Float): Double {
    return MIN_FREQ * (MAX_FREQ / MIN_FREQ).pow(fraction.toDouble().coerceIn(0.0, 1.0))
}

private fun dbToFraction(db: Float): Float {
    return ((MAX_DB - db) / (MAX_DB - MIN_DB)).coerceIn(0f, 1f)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAxisLabel(
    measurer: TextMeasurer,
    text: String,
    topLeft: Offset,
    style: TextStyle
) {
    val result = measurer.measure(text, style)
    drawText(result, topLeft = topLeft)
}
