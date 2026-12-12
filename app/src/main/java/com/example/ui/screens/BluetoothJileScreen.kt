package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothSearching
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bluetooth.BluetoothUiState
import com.example.bluetooth.BtConnectionState
import com.example.bluetooth.DiscoveredBtDevice
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberPrimary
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

/**
 * Jile Car Audio DSP Bluetooth Communication Screen (Classic SPP + BLE GATT + Loopback Test + Protocol Log).
 */
@Composable
fun BluetoothJileScreen(
    btState: BluetoothUiState,
    onPermissionsUpdated: () -> Unit,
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Jile DSP Connection Status Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ConsolePanel)
                .border(1.dp, if (isConnected) PhosphorGreen else ConsoleBorder, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isConnected) PhosphorGreen.copy(alpha = 0.2f) else ObsidianVoid),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                isConnected -> Icons.Default.BluetoothConnected
                                btState.isScanning -> Icons.Default.BluetoothSearching
                                else -> Icons.Default.Bluetooth
                            },
                            contentDescription = null,
                            tint = if (isConnected) PhosphorGreen else ElectricCyan
                        )
                    }
                    Column {
                        Text(
                            text = btState.connectedDeviceName ?: "Jile Car Audio DSP",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "${btState.connectionState.label} (${btState.transportType.label})",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isConnected) PhosphorGreen else TextSecondary
                        )
                    }
                }

                Text(
                    text = "TX:${btState.txPacketCount} RX:${btState.rxPacketCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberBright
                )
            }

            if (btState.lastError != null) {
                Text(
                    text = btState.lastError,
                    style = MaterialTheme.typography.bodySmall,
                    color = SignalRed
                )
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!btState.hasPermissions) {
                    Button(
                        onClick = { permLauncher.launch(permissionsNeeded) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianVoid),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bt_grant_permission_btn")
                    ) {
                        Text("อนุญาตสิทธิ์ Bluetooth", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = { if (btState.isScanning) onStopScan() else onStartScan() },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = ObsidianVoid),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bt_scan_btn")
                    ) {
                        Text(if (btState.isScanning) "หยุดสแกน" else "สแกนหา Jile DSP", fontWeight = FontWeight.Bold)
                    }
                }

                if (isConnected) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        modifier = Modifier.weight(0.8f)
                    ) {
                        Text("ตัดการเชื่อมต่อ", color = SignalRed)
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

        // 2. Auto-Sync, Full Sync & Hardware DSP Memory Slots (M1..M6)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ConsolePanel)
                .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Sync เรียลไทม์ไปยัง Jile DSP", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("ส่งแพ็กเก็ตจูนทันทีที่เลื่อนเฟดเดอร์หรือจุดกราฟ", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Switch(
                    checked = btState.autoSyncOnTune,
                    onCheckedChange = onToggleAutoSync,
                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = PhosphorGreen)
                )
            }

            Button(
                onClick = onFullSync,
                enabled = isConnected,
                colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen, contentColor = ObsidianVoid),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bt_full_sync_btn")
            ) {
                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                Text("ซิงค์ค่าทั้งหมดไปที่เครื่อง Jile DSP ตอนนี้", fontWeight = FontWeight.Bold)
            }

            Text("หน่วยความจำบนเครื่อง Jile DSP (Hardware Slots)", style = MaterialTheme.typography.labelMedium, color = AmberBright)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (slot in 1..6) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(ObsidianVoid)
                            .border(1.dp, ConsoleBorder, RoundedCornerShape(7.dp))
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("M$slot", style = MaterialTheme.typography.labelMedium, color = AmberBright, fontWeight = FontWeight.Bold)
                        Text(
                            text = "LOAD",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(enabled = isConnected) { onRecallHardwareSlot(slot) }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        Text(
                            text = "SAVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = PhosphorGreen,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(enabled = isConnected) { onSaveHardwareSlot(slot) }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // 3. Discovered & Paired Devices List
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ConsolePanel)
                .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "อุปกรณ์ Bluetooth ที่พบ (${btState.devices.size})",
                style = MaterialTheme.typography.titleSmall,
                color = AmberBright
            )

            if (btState.devices.isEmpty()) {
                Text(
                    text = "ยังไม่พบอุปกรณ์บลูทูธ กด \"สแกนหา Jile DSP\" หรือจับคู่บลูทูธของรถในตั้งค่าเครื่องก่อน",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            } else {
                btState.devices.forEach { dev ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianVoid)
                            .border(1.dp, if (dev.isLikelyJile) AmberPrimary else ConsoleBorder, RoundedCornerShape(8.dp))
                            .clickable { onConnectDevice(dev) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(dev.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                if (dev.isLikelyJile) {
                                    Text(
                                        text = "JILE DSP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberBright,
                                        modifier = Modifier
                                            .background(AmberDim, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${dev.address} • ${if (dev.isBle) "BLE" else "Classic SPP"}${if (dev.isPaired) " • Paired" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Text("เชื่อมต่อ", style = MaterialTheme.typography.labelSmall, color = ElectricCyan, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 4. Live Jile Protocol Hex Packet Monitor
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianVoid)
                .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "JILE PROTOCOL MONITOR (FRAME 0xAA 0x55)",
                style = MaterialTheme.typography.labelMedium,
                color = PhosphorGreen
            )
            if (btState.logs.isEmpty()) {
                Text("ยังไม่มีทราฟฟิกแพ็กเก็ต", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            } else {
                btState.logs.take(12).forEach { log ->
                    val dirColor = when (log.direction) {
                        "TX" -> AmberBright
                        "RX" -> PhosphorGreen
                        else -> ElectricCyan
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
