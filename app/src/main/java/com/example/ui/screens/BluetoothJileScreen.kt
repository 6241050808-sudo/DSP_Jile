package com.example.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bluetooth.BluetoothUiState
import com.example.bluetooth.BtConnectionState
import com.example.bluetooth.DiscoveredBtDevice
import com.example.ui.theme.LocalDspPalette

/**
 * Dual-Mode Bluetooth Screen:
 * 1) Standard Bluetooth Audio (A2DP) — detects & routes real-time 2.1 DSP sound to regular BT speakers/car headunits
 * 2) Jile DSP Hardware Link (Classic SPP + BLE GATT + Loopback Test + 0xAA 0x55 Hex Protocol Log)
 */
@Composable
fun BluetoothJileScreen(
    btState: BluetoothUiState,
    onPermissionsUpdated: () -> Unit,
    onRefreshStandardBt: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectDevice: (DiscoveredBtDevice) -> Unit,
    onStartLoopbackTest: () -> Unit,
    onDisconnect: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onFullSync: () -> Unit,
    onSaveHardwareSlot: (Int) -> Unit,
    onRecallHardwareSlot: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDspPalette.current
    val context = LocalContext.current

    val permissionsNeeded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            android.Manifest.permission.BLUETOOTH_SCAN,
            android.Manifest.permission.BLUETOOTH_CONNECT
        )
    } else {
        arrayOf(
            android.Manifest.permission.BLUETOOTH,
            android.Manifest.permission.BLUETOOTH_ADMIN,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onPermissionsUpdated()
    }

    val isConnected = btState.connectionState == BtConnectionState.CONNECTED
    val a2dpName = btState.activeAudioBtDeviceName

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Standard Bluetooth Audio (A2DP) Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel)
                .border(
                    width = 1.dp,
                    color = if (a2dpName != null) palette.secondary else palette.border,
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(12.dp)
                .testTag("bt_standard_audio_card"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (a2dpName != null) palette.secondary.copy(alpha = 0.2f) else palette.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speaker,
                            contentDescription = null,
                            tint = if (a2dpName != null) palette.secondary else palette.primaryBright
                        )
                    }
                    Column {
                        Text(
                            text = "บลูทูธเสียงทั่วไป (Standard BT Audio / A2DP)",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (a2dpName != null) "เชื่อมต่อเสียงออก: $a2dpName"
                            else "ยังไม่ได้เชื่อมลำโพง/เครื่องเสียงรถผ่าน A2DP",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (a2dpName != null) palette.secondary else palette.textSecondary
                        )
                    }
                }
            }

            Text(
                text = "ใช้สำหรับส่งสัญญาณเสียง 2.1 ที่จูนจากแอปออกไปยังลำโพงบลูทูธทั่วไป หรือวิทยุติดรถยนต์ที่รองรับ BT Audio",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRefreshStandardBt,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bt_refresh_a2dp_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("รีเฟรชสถานะ", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.tertiary,
                        contentColor = palette.background
                    ),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("bt_open_system_settings_btn")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ตั้งค่าบลูทูธเครื่อง", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 2. Jile DSP Data Connection Status Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel)
                .border(1.dp, if (isConnected) palette.secondary else palette.border, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isConnected) palette.secondary.copy(alpha = 0.2f) else palette.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isConnected) Icons.Default.BluetoothConnected else Icons.Default.Bluetooth,
                            contentDescription = null,
                            tint = if (isConnected) palette.secondary else palette.tertiary
                        )
                    }
                    Column {
                        Text(
                            text = btState.connectedDeviceName ?: "ส่งข้อมูลผ่าน Jile Car Audio DSP",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${btState.connectionState.label} (${btState.transportType.label})",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isConnected) palette.secondary else palette.textSecondary
                        )
                    }
                }

                Text(
                    text = "TX:${btState.txPacketCount} RX:${btState.rxPacketCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primaryBright
                )
            }

            if (btState.lastError != null) {
                Text(
                    text = btState.lastError,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.danger
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!btState.hasPermissions) {
                    Button(
                        onClick = { permLauncher.launch(permissionsNeeded) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.tertiary, contentColor = palette.background),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bt_grant_permission_btn")
                    ) {
                        Text("อนุญาตสิทธิ์ Bluetooth", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = { if (btState.isScanning) onStopScan() else onStartScan() },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bt_scan_btn")
                    ) {
                        Text(if (btState.isScanning) "หยุดสแกน" else "สแกนหา Jile / BT", fontWeight = FontWeight.Bold)
                    }
                }

                if (isConnected) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        modifier = Modifier.weight(0.8f)
                    ) {
                        Text("ตัดการเชื่อมต่อ", color = palette.danger)
                    }
                } else {
                    OutlinedButton(
                        onClick = onStartLoopbackTest,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bt_loopback_btn")
                    ) {
                        Text("ทดสอบโปรโตคอล (Loopback)", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // 3. Auto-Sync, Full Sync & Hardware DSP Memory Slots (M1..M6)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Sync เรียลไทม์ไปยัง Jile DSP", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                    Text("ส่งแพ็กเก็ตจูน 2.1 ทันทีที่เลื่อนเฟดเดอร์หรือจุดกราฟ", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
                Switch(
                    checked = btState.autoSyncOnTune,
                    onCheckedChange = onToggleAutoSync,
                    colors = SwitchDefaults.colors(checkedThumbColor = palette.background, checkedTrackColor = palette.secondary)
                )
            }

            Button(
                onClick = onFullSync,
                enabled = isConnected,
                colors = ButtonDefaults.buttonColors(containerColor = palette.secondary, contentColor = palette.background),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bt_full_sync_btn")
            ) {
                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                Text("ซิงค์ค่าทั้งหมด 2.1 ไปที่เครื่อง Jile DSP", fontWeight = FontWeight.Bold)
            }

            Text("หน่วยความจำบนเครื่อง Jile DSP (Hardware Slots)", style = MaterialTheme.typography.labelMedium, color = palette.primaryBright)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (slot in 1..6) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(palette.background)
                            .border(1.dp, palette.border, RoundedCornerShape(7.dp))
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("M$slot", style = MaterialTheme.typography.labelMedium, color = palette.primaryBright, fontWeight = FontWeight.Bold)
                        Text(
                            text = "LOAD",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.tertiary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(enabled = isConnected) { onRecallHardwareSlot(slot) }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        Text(
                            text = "SAVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(enabled = isConnected) { onSaveHardwareSlot(slot) }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // 4. Discovered & Paired Devices List
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "อุปกรณ์ Bluetooth ที่พบ (${btState.devices.size})",
                style = MaterialTheme.typography.titleSmall,
                color = palette.primaryBright
            )

            if (btState.devices.isEmpty()) {
                Text(
                    text = "ยังไม่พบอุปกรณ์บลูทูธ กด \"สแกนหา Jile / BT\" หรือจับคู่บลูทูธในตั้งค่าเครื่องก่อน",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                btState.devices.forEach { dev ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.background)
                            .border(1.dp, if (dev.isLikelyJile) palette.primary else palette.border, RoundedCornerShape(8.dp))
                            .clickable { onConnectDevice(dev) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(dev.name, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                if (dev.isLikelyJile) {
                                    Text(
                                        text = "JILE DSP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.primaryBright,
                                        modifier = Modifier
                                            .background(palette.primaryDim, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${dev.address} • ${if (dev.isBle) "BLE" else "Classic SPP / BT"}${if (dev.isPaired) " • Paired" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        Text("เชื่อมต่อ", style = MaterialTheme.typography.labelSmall, color = palette.tertiary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 5. Live Jile Protocol Hex Packet Monitor
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.background)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "JILE PROTOCOL MONITOR (FRAME 0xAA 0x55)",
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary
            )
            if (btState.logs.isEmpty()) {
                Text("ยังไม่มีทราฟฟิกแพ็กเก็ต", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            } else {
                btState.logs.take(12).forEach { log ->
                    val dirColor = when (log.direction) {
                        "TX" -> palette.primaryBright
                        "RX" -> palette.secondary
                        else -> palette.tertiary
                    }
                    Text(
                        text = "${log.timestamp} [${log.direction}] ${log.message}",
                        style = MaterialTheme.typography.labelSmall,
                        color = dirColor
                    )
                }
            }
        }
    }
}
