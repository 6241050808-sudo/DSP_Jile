package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.dsp.DspChannel
import com.example.ui.theme.LocalDspPalette

/**
 * Clean 2.1 Channel Selector Bar: [ L ] [ Link L-R ] [ R ]   |   [ SUB (.1) ]
 */
@Composable
fun ChannelSelectorBar(
    channels: List<DspChannel>,
    selectedChannelId: Int,
    linkLR: Boolean,
    channelLevels: FloatArray,
    onSelectChannel: (Int) -> Unit,
    onToggleLinkLR: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDspPalette.current
    val chL = channels.getOrNull(0)
    val chR = channels.getOrNull(1)
    val chSub = channels.getOrNull(2)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.panel, RoundedCornerShape(10.dp))
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // L + Link + R group
        Row(
            modifier = Modifier
                .weight(1.4f)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.background)
                .border(
                    1.dp,
                    if (linkLR) palette.primary.copy(alpha = 0.55f) else palette.border,
                    RoundedCornerShape(8.dp)
                )
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (chL != null) {
                Channel21Chip(
                    channel = chL,
                    isSelected = selectedChannelId == 0,
                    accentColor = palette.channelColors[0],
                    meterLevel = channelLevels.getOrElse(0) { 0f },
                    onClick = { onSelectChannel(0) },
                    modifier = Modifier.weight(1f)
                )
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (linkLR) palette.primaryDim else palette.panel)
                    .clickable { onToggleLinkLR() }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("link_lr_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (linkLR) Icons.Default.Link else Icons.Default.LinkOff,
                    contentDescription = "Link L-R",
                    tint = if (linkLR) palette.primaryBright else palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (chR != null) {
                Channel21Chip(
                    channel = chR,
                    isSelected = selectedChannelId == 1,
                    accentColor = palette.channelColors[1],
                    meterLevel = channelLevels.getOrElse(1) { 0f },
                    onClick = { onSelectChannel(1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // SUB (.1) button
        if (chSub != null) {
            Channel21Chip(
                channel = chSub,
                isSelected = selectedChannelId == 2,
                accentColor = palette.channelColors[2],
                meterLevel = channelLevels.getOrElse(2) { 0f },
                onClick = { onSelectChannel(2) },
                modifier = Modifier.weight(0.9f)
            )
        }
    }
}

@Composable
private fun Channel21Chip(
    channel: DspChannel,
    isSelected: Boolean,
    accentColor: Color,
    meterLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDspPalette.current
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .background(if (isSelected) accentColor else palette.panel)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("channel_chip_${channel.code}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(
                    when {
                        channel.muted -> palette.danger
                        meterLevel > 0.08f -> palette.secondary
                        isSelected -> palette.background
                        else -> palette.textMuted
                    }
                )
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = "${channel.code} ${channel.shortName}",
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) palette.background else palette.textPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * Theme-aware Segmented Pro-Audio LED VU Meter (Horizontal or Vertical).
 */
@Composable
fun SegmentedLedMeter(
    level: Float,
    segments: Int = 14,
    isVertical: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalDspPalette.current
    Canvas(modifier = modifier) {
        val litCount = (level.coerceIn(0f, 1f) * segments).toInt()
        val gap = 2.dp.toPx()
        if (isVertical) {
            val segH = ((size.height - gap * (segments - 1)) / segments).coerceAtLeast(1f)
            for (i in 0 until segments) {
                val frac = (i + 1).toFloat() / segments
                val segColor = when {
                    frac > 0.85f -> palette.danger
                    frac > 0.68f -> palette.warning
                    else -> palette.secondary
                }
                val y = size.height - (i + 1) * segH - i * gap
                drawRoundRect(
                    color = if (i < litCount) segColor else segColor.copy(alpha = 0.16f),
                    topLeft = Offset(0f, y),
                    size = Size(size.width, segH),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        } else {
            val segW = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(1f)
            for (i in 0 until segments) {
                val frac = (i + 1).toFloat() / segments
                val segColor = when {
                    frac > 0.85f -> palette.danger
                    frac > 0.68f -> palette.warning
                    else -> palette.secondary
                }
                val x = i * (segW + gap)
                drawRoundRect(
                    color = if (i < litCount) segColor else segColor.copy(alpha = 0.16f),
                    topLeft = Offset(x, 0f),
                    size = Size(segW, size.height),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
    }
}

@Composable
fun MasterMeterBar(
    leftLevel: Float,
    rightLevel: Float,
    gainReductionDb: Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalDspPalette.current
    Row(
        modifier = modifier
            .background(palette.background, RoundedCornerShape(8.dp))
            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("L", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                SegmentedLedMeter(level = leftLevel, segments = 16, modifier = Modifier.weight(1f).height(6.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("R", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                SegmentedLedMeter(level = rightLevel, segments = 16, modifier = Modifier.weight(1f).height(6.dp))
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("GR", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            Text(
                text = "-${"%.1f".format(gainReductionDb)}dB",
                style = MaterialTheme.typography.labelSmall,
                color = if (gainReductionDb > 0.5f) palette.primaryBright else palette.secondary
            )
        }
    }
}
