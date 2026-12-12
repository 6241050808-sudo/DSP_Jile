package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bluetooth.BluetoothUiState
import com.example.bluetooth.BtConnectionState
import com.example.dsp.AudioSource
import com.example.dsp.DelayUnit
import com.example.dsp.MasterEffects
import com.example.dsp.RtaSmoothing
import com.example.dsp.SpectrumSource
import com.example.ui.DspSection
import com.example.ui.theme.DspThemeId
import com.example.ui.theme.LocalDspPalette
import com.example.ui.theme.paletteForTheme
import kotlin.math.roundToInt

/**
 * Unified Settings & Theme Hub:
 * - Real-time Spectrum Analyzer setup (System Playing Music vs Direct Microphone, Gain, Smoothing)
 * - 5 Curated Themes
 * - Jile DSP Hardware Input Source (BT Audio, USB, AUX, Optical)
 * - Master Volume, Global Bypass, Solo Audition, Delay Unit
 * - Navigation shortcuts to Bluetooth, Presets/Share, and Beginner's Guide
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    currentTheme: DspThemeId,
    effects: MasterEffects,
    delayUnit: DelayUnit,
    showRta: Boolean,
    spectrumSource: SpectrumSource,
    rtaGainDb: Float,
    rtaSmoothing: RtaSmoothing,
    rtaDspWeighted: Boolean,
    hasAudioPermission: Boolean,
    rtaStatusNote: String?,
    soloAudition: Boolean,
    presetName: String,
    presetCount: Int,
    btState: BluetoothUiState,
    onSelectTheme: (DspThemeId) -> Unit,
    onSelectSource: (AudioSource) -> Unit,
    onToggleRta: (Boolean) -> Unit,
    onSelectSpectrumSource: (SpectrumSource) -> Unit,
    onUpdateRtaGainDb: (Float) -> Unit,
    onSelectRtaSmoothing: (RtaSmoothing) -> Unit,
    onToggleRtaDspWeighted: (Boolean) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onToggleGlobalBypass: (Boolean) -> Unit,
    onToggleSoloAudition: () -> Unit,
    onSelectDelayUnit: (DelayUnit) -> Unit,
    onUpdateMasterVolume: (Float) -> Unit,
    onToggleMasterMute: () -> Unit,
    onNavigateSection: (DspSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDspPalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Spectrum Analyzer Configuration (Device Music vs Direct Mobile Microphone)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(12.dp)
                .testTag("settings_rta_card"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = palette.secondary)
                    Column {
                        Text(
                            text = "สเปคตรัมเสียงสด (Live RTA Spectrum)",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.primaryBright,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = rtaStatusNote ?: "อ่านค่าความถี่ 25Hz–16kHz แบบเรียลไทม์",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasAudioPermission) palette.secondary else palette.warning
                        )
                    }
                }
                Switch(
                    checked = showRta,
                    onCheckedChange = onToggleRta,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.background,
                        checkedTrackColor = palette.secondary
                    ),
                    modifier = Modifier.testTag("settings_rta_switch")
                )
            }

            if (!hasAudioPermission) {
                Button(
                    onClick = onRequestAudioPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.tertiary,
                        contentColor = palette.background
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_rta_perm_btn")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("อนุญาตสิทธิ์อ่านเสียงในเครื่อง / ไมโครโฟน", fontWeight = FontWeight.Bold)
                }
            }

            // Selectable Spectrum Source: Device Playing Music vs Mobile Microphone
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpectrumSource.entries.forEach { src ->
                    val selected = spectrumSource == src
                    val icon = if (src == SpectrumSource.DEVICE_MUSIC) Icons.Default.MusicNote else Icons.Default.Mic
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) palette.primaryDim else palette.background)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) palette.primary else palette.border,
                                shape = RoundedCornerShape(9.dp)
                            )
                            .clickable { onSelectSpectrumSource(src) }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                            .testTag("rta_source_${src.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) palette.primaryBright else palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = src.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) palette.primaryBright else palette.textPrimary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // Adjustable RTA Gain / Sensitivity (-12 dB .. +24 dB)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val sign = if (rtaGainDb >= 0f) "+" else ""
                Text(
                    text = "ปรับความไวสเปคตรัม (RTA Gain): $sign${rtaGainDb.roundToInt()} dB",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary
                )
                Slider(
                    value = rtaGainDb,
                    onValueChange = onUpdateRtaGainDb,
                    valueRange = -12f..24f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.secondary,
                        activeTrackColor = palette.secondary
                    ),
                    modifier = Modifier.testTag("settings_rta_gain_slider")
                )
            }

            // Adjustable RTA Response Smoothing
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "การตอบสนองกราฟ",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RtaSmoothing.entries.forEach { mode ->
                        ToolbarChip(
                            label = mode.label,
                            active = rtaSmoothing == mode,
                            activeColor = palette.tertiary,
                            onClick = { onSelectRtaSmoothing(mode) },
                            tag = "rta_smooth_${mode.name.lowercase()}"
                        )
                    }
                }
            }

            SettingsSwitchRow(
                title = "แสดงผลร่วมกับเส้น EQ / Crossover (DSP Preview)",
                subtitle = "ให้แท่งสเปคตรัมและมิเตอร์ขยับตามค่า EQ/ครอสโอเวอร์ที่จูนไว้",
                checked = rtaDspWeighted,
                tag = "settings_rta_dsp_weighted_switch",
                onCheckedChange = onToggleRtaDspWeighted
            )
        }

        // 2. Shortcuts to Bluetooth, Presets & Guide
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "เครื่องมือระบบ & การเชื่อมต่อ",
                style = MaterialTheme.typography.titleSmall,
                color = palette.primaryBright,
                fontWeight = FontWeight.Bold
            )

            val btSummary = buildString {
                val jileOk = btState.connectionState == BtConnectionState.CONNECTED
                val a2dpName = btState.activeAudioBtDeviceName
                if (jileOk) append("Jile: ${btState.connectedDeviceName}")
                else append("Jile: ยังไม่เชื่อม")
                append(" • ")
                if (a2dpName != null) append("BT Audio: $a2dpName")
                else append("BT Audio: รอเชื่อมต่อ")
            }

            SettingsNavRow(
                icon = Icons.Default.Bluetooth,
                title = "บลูทูธ (ปรกติ A2DP & Jile DSP)",
                subtitle = btSummary,
                accent = palette.tertiary,
                tag = "open_bt_from_settings",
                onClick = { onNavigateSection(DspSection.BLUETOOTH) }
            )

            SettingsNavRow(
                icon = Icons.Default.Bookmarks,
                title = "บันทึกค่าจูน & แชร์พรีเซ็ต (Presets)",
                subtitle = "กำลังใช้: $presetName • บันทึกไว้ $presetCount รายการ",
                accent = palette.primary,
                tag = "open_presets_from_settings",
                onClick = { onNavigateSection(DspSection.PRESETS) }
            )

            SettingsNavRow(
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                title = "คู่มือการใช้งานเบื้องต้น (ระบบ 2.1)",
                subtitle = "ขั้นตอนจูน ครอสโอเวอร์ ดีเลย์ EQ และการเชื่อมบลูทูธ",
                accent = palette.secondary,
                tag = "open_guide_from_settings",
                onClick = { onNavigateSection(DspSection.GUIDE) }
            )
        }

        // 3. 5 Curated Themes Menu
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Palette, contentDescription = null, tint = palette.primaryBright)
                Column {
                    Text(
                        text = "ธีมหน้าจอ (Theme 5 สไตล์)",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.primaryBright,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "เลือกโทนสีที่เหมาะกับแสงในรถหรือห้องสตูดิโอ",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            DspThemeId.entries.forEach { themeId ->
                val preview = paletteForTheme(themeId)
                val selected = themeId == currentTheme
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) palette.panelElevated else palette.background)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) preview.primary else palette.border,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectTheme(themeId) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("theme_${themeId.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                            SwatchDot(preview.background, palette.border)
                            SwatchDot(preview.primary, palette.border)
                            SwatchDot(preview.secondary, palette.border)
                            SwatchDot(preview.tertiary, palette.border)
                        }
                        Column {
                            Text(
                                text = themeId.titleTh,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) palette.primaryBright else palette.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = themeId.subtitleTh,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "กำลังใช้งาน",
                            tint = palette.secondary
                        )
                    }
                }
            }
        }

        // 4. Jile DSP Hardware Input Source & DSP Preferences
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "อินพุตเครื่อง Jile DSP & เสียงหลัก",
                style = MaterialTheme.typography.titleSmall,
                color = palette.tertiary,
                fontWeight = FontWeight.Bold
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AudioSource.entries.forEach { src ->
                    ToolbarChip(
                        label = src.label,
                        active = effects.inputSource == src,
                        activeColor = palette.tertiary,
                        onClick = { onSelectSource(src) },
                        tag = "settings_source_${src.name.lowercase()}"
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onToggleMasterMute,
                    modifier = Modifier.testTag("settings_master_mute_btn")
                ) {
                    Icon(
                        imageVector = if (effects.masterMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Master Mute",
                        tint = if (effects.masterMuted) palette.danger else palette.secondary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Master Volume: ${if (effects.masterMuted) "MUTE" else "${effects.masterVolumeDb.roundToInt()} dB"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary
                    )
                    Slider(
                        value = effects.masterVolumeDb,
                        onValueChange = onUpdateMasterVolume,
                        valueRange = -48f..6f,
                        enabled = !effects.masterMuted,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primary,
                            activeTrackColor = palette.primary
                        )
                    )
                }
            }

            SettingsSwitchRow(
                title = "Global DSP Bypass (บายพาสทั้งระบบ)",
                subtitle = "เปรียบเทียบเสียงดิบก่อนปรับแต่งกับเสียงหลังผ่าน DSP",
                checked = effects.globalBypass,
                tag = "settings_bypass_switch",
                onCheckedChange = onToggleGlobalBypass
            )

            SettingsSwitchRow(
                title = "ฟังเดี่ยวเฉพาะแชนแนลที่เลือก (Solo Audition)",
                subtitle = "ส่งคำสั่งฟังเฉพาะ L, R หรือ SUB แยกเดี่ยวระหว่างจูน",
                checked = soloAudition,
                tag = "settings_solo_switch",
                onCheckedChange = { onToggleSoloAudition() }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "หน่วยวัด Time Alignment",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DelayUnit.entries.forEach { unit ->
                        ToolbarChip(
                            label = unit.label,
                            active = delayUnit == unit,
                            onClick = { onSelectDelayUnit(unit) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwatchDot(color: Color, border: Color) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, border, CircleShape)
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    val palette = LocalDspPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.background)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.textMuted)
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalDspPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.background,
                checkedTrackColor = palette.secondary
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}
