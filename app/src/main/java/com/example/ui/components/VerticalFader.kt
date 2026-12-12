package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import kotlin.math.roundToInt

/**
 * Precision vertical audio fader matching studio/car DSP consoles.
 * Supports tap-to-jump and smooth vertical drag; double-tap resets to center/defaultValue.
 */
@Composable
fun VerticalFader(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    defaultValue: Float = 0f,
    isCenterZero: Boolean = true,
    activeColor: Color = AmberPrimary,
    enabled: Boolean = true,
    width: Dp = 36.dp,
    height: Dp = 136.dp,
    modifier: Modifier = Modifier
) {
    val currentOnChange by rememberUpdatedState(onValueChange)
    val minVal = valueRange.start
    val maxVal = valueRange.endInclusive
    val norm = ((value - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .pointerInput(enabled, minVal, maxVal) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onDoubleTap = { currentOnChange(defaultValue.coerceIn(minVal, maxVal)) },
                    onTap = { pos ->
                        val pad = 12.dp.toPx()
                        val trackH = (size.height - pad * 2f).coerceAtLeast(1f)
                        val frac = (1f - ((pos.y - pad) / trackH)).coerceIn(0f, 1f)
                        val next = minVal + frac * (maxVal - minVal)
                        currentOnChange((next * 10f).roundToInt() / 10f)
                    }
                )
            }
            .pointerInput(enabled, minVal, maxVal) {
                if (!enabled) return@pointerInput
                detectDragGestures { change, _ ->
                    change.consume()
                    val pad = 12.dp.toPx()
                    val trackH = (size.height - pad * 2f).coerceAtLeast(1f)
                    val frac = (1f - ((change.position.y - pad) / trackH)).coerceIn(0f, 1f)
                    val next = minVal + frac * (maxVal - minVal)
                    currentOnChange((next * 10f).roundToInt() / 10f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 12.dp.toPx()
            val trackH = (size.height - pad * 2f).coerceAtLeast(1f)
            val centerX = size.width * 0.5f

            // Tick marks
            for (t in 0..6) {
                val ty = pad + (t / 6f) * trackH
                val tickW = if (t == 3 && isCenterZero) 10.dp.toPx() else 6.dp.toPx()
                drawLine(
                    color = if (t == 3 && isCenterZero) TextMuted else ConsoleBorder,
                    start = Offset(centerX - tickW - 4.dp.toPx(), ty),
                    end = Offset(centerX - 4.dp.toPx(), ty),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = if (t == 3 && isCenterZero) TextMuted else ConsoleBorder,
                    start = Offset(centerX + 4.dp.toPx(), ty),
                    end = Offset(centerX + tickW + 4.dp.toPx(), ty),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Track groove
            val grooveW = 6.dp.toPx()
            drawRoundRect(
                color = ObsidianVoid,
                topLeft = Offset(centerX - grooveW * 0.5f, pad),
                size = Size(grooveW, trackH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )

            // Active fill
            val thumbY = pad + (1f - norm) * trackH
            val fillColor = if (enabled) activeColor else TextMuted
            if (isCenterZero) {
                val zeroNorm = ((0f - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)
                val zeroY = pad + (1f - zeroNorm) * trackH
                val topY = minOf(thumbY, zeroY)
                val barH = kotlin.math.abs(thumbY - zeroY)
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(centerX - grooveW * 0.5f, topY),
                    size = Size(grooveW, barH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            } else {
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(centerX - grooveW * 0.5f, thumbY),
                    size = Size(grooveW, pad + trackH - thumbY),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }

            // Fader Cap
            val capW = 24.dp.toPx()
            val capH = 14.dp.toPx()
            drawRoundRect(
                color = Color(0xFF334155),
                topLeft = Offset(centerX - capW * 0.5f, thumbY - capH * 0.5f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            drawLine(
                color = if (enabled) TextPrimary else TextMuted,
                start = Offset(centerX - capW * 0.36f, thumbY),
                end = Offset(centerX + capW * 0.36f, thumbY),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}
