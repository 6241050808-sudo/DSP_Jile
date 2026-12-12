package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import com.example.dsp.ChannelGroupMode
import com.example.dsp.DspChannel
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ChannelPairColors
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsolePanel
import com.example.ui.theme.ConsolePanelElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SignalYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Channel strip selector (A..H) with pair linking (1-2, 3-4, 5-6, 7-8) and quick grouping pills.
 */
@Composable
fun ChannelSelectorBar(
    channels: List<DspChannel>,
    selectedChannelId: Int,
    linkedPairs: Set<Int>,
    activeGroup: ChannelGroupMode,
    channelLevels: FloatArray,
    onSelectChannel: (Int) -> Unit,
    onTogglePairLink: (Int) -> Unit,
    onSelectGroup: (ChannelGroupMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ConsolePanel, RoundedCornerShape(10.dp))
            .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Channel chips A..H grouped in pairs with link toggle buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (pair in 0 until 4) {
                val pairColor = ChannelPairColors[pair]
                val isLinked = pair in linkedPairs
                val chA = channels.getOrNull(pair * 2)
                val chB = channels.getOrNull(pair * 2 + 1)

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(ObsidianVoid)
                        .border(
                            1.dp,
                            if (isLinked) pairColor.copy(alpha = 0.6f) else ConsoleBorder,
                            RoundedCornerShape(8.dp)
                        )
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (chA != null) {
                        ChannelChip(
                            channel = chA,
                            isSelected = chA.id == selectedChannelId,
                            accentColor = pairColor,
                            meterLevel = channelLevels.getOrElse(chA.id) { 0f },
                            onClick = { onSelectChannel(chA.id) }
                        )
                    }

                    // Pair link button (matches JL Audio TüN 1-2, 3-4, 5-6, 7-8 link icon)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isLinked) pairColor.copy(alpha = 0.22f) else ConsolePanel)
                            .clickable { onTogglePairLink(pair) }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("link_pair_$pair"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isLinked) Icons.Default.Link else Icons.Default.LinkOff,
                            contentDescription = "Link pair ${pair + 1}",
                            tint = if (isLinked) pairColor else TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (chB != null) {
                        ChannelChip(
                            channel = chB,
                            isSelected = chB.id == selectedChannelId,
                            accentColor = pairColor,
                            meterLevel = channelLevels.getOrElse(chB.id) { 0f },
                            onClick = { onSelectChannel(chB.id) }
                        )
                    }
                }
            }
        }

        // Grouping Mode Pills (matches a/d/s/ Grouping Front / Rear / Bass / All)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "GROUP:",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            listOf(
                ChannelGroupMode.FRONT,
                ChannelGroupMode.REAR,
                ChannelGroupMode.BASS,
                ChannelGroupMode.ALL
            ).forEach { group ->
                val active = activeGroup == group
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) AmberDim else ConsolePanelElevated)
                        .border(1.dp, if (active) AmberPrimary else ConsoleBorder, RoundedCornerShape(6.dp))
                        .clickable { onSelectGroup(group) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("group_${group.name.lowercase()}")
                ) {
                    Text(
                        text = group.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) AmberBright else TextSecondary,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelChip(
    channel: DspChannel,
    isSelected: Boolean,
    accentColor: Color,
    meterLevel: Float,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .background(if (isSelected) accentColor else ConsolePanel)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("channel_chip_${channel.code}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(
                    when {
                        channel.muted -> SignalRed
                        meterLevel > 0.08f -> PhosphorGreen
                        isSelected -> ObsidianVoid
                        else -> TextMuted
                    }
                )
        )
        Column {
            Text(
                text = "${channel.code} ${channel.shortName}",
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) ObsidianVoid else TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Segmented Pro-Audio LED VU Meter (Horizontal or Vertical).
 */
@Composable
fun SegmentedLedMeter(
    level: Float,
    segments: Int = 14,
    isVertical: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val litCount = (level.coerceIn(0f, 1f) * segments).toInt()
        val gap = 2.dp.toPx()
        if (isVertical) {
            val segH = ((size.height - gap * (segments - 1)) / segments).coerceAtLeast(1f)
            for (i in 0 until segments) {
                val frac = (i + 1).toFloat() / segments
                val segColor = when {
                    frac > 0.85f -> SignalRed
                    frac > 0.68f -> SignalYellow
                    else -> PhosphorGreen
                }
                val y = size.height - (i + 1) * segH - i * gap
                drawRoundRect(
                    color = if (i < litCount) segColor else segColor.copy(alpha = 0.14f),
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
                    frac > 0.85f -> SignalRed
                    frac > 0.68f -> SignalYellow
                    else -> PhosphorGreen
                }
                val x = i * (segW + gap)
                drawRoundRect(
                    color = if (i < litCount) segColor else segColor.copy(alpha = 0.14f),
                    topLeft = Offset(x, 0f),
                    size = Size(segW, size.height),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
    }
}

/**
 * Master L/R Output Meter Strip with dB scale.
 */
@Composable
fun MasterMeterBar(
    leftLevel: Float,
    rightLevel: Float,
    gainReductionDb: Float,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(ObsidianVoid, RoundedCornerShape(8.dp))
            .border(1.dp, ConsoleBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("L", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                SegmentedLedMeter(
                    level = leftLevel,
                    segments = 18,
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("R", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                SegmentedLedMeter(
                    level = rightLevel,
                    segments = 18,
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(2.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text("COMP GR", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(
                text = "-${"%.1f".format(gainReductionDb)} dB",
                style = MaterialTheme.typography.labelMedium,
                color = if (gainReductionDb > 0.5f) AmberBright else PhosphorGreen
            )
        }
    }
}
