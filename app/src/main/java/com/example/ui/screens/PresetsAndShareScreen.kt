package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PresetEntity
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
 * Preset Manager & Sharing Screen:
 * - Save current tuning to Room database for reuse
 * - Pin quick-access presets to the top console bar
 * - Share presets as .jiledsp file or compressed JILE-DSP-v1 share code via Android Share Sheet
 * - Import presets from pasted share code/JSON or picked file
 */
@Composable
fun PresetsAndShareScreen(
    currentPresetName: String,
    presets: List<PresetEntity>,
    onSavePreset: (name: String, description: String) -> Unit,
    onLoadPreset: (PresetEntity) -> Unit,
    onTogglePin: (PresetEntity) -> Unit,
    onDeletePreset: (PresetEntity) -> Unit,
    onCopyShareCode: () -> String,
    onShareCodeText: () -> Unit,
    onShareFile: () -> Unit,
    onImportText: (String) -> Unit,
    onImportFileUri: (android.net.Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    var saveName by remember(currentPresetName) { mutableStateOf(currentPresetName) }
    var saveDesc by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importInput by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportFileUri(uri)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Save Current Tuning Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ConsolePanel)
                .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "บันทึกค่าการปรับแต่งเสียง (Save Preset)",
                style = MaterialTheme.typography.titleSmall,
                color = AmberBright
            )
            OutlinedTextField(
                value = saveName,
                onValueChange = { saveName = it },
                label = { Text("ชื่อพรีเซ็ต (เช่น รถเก๋ง SQ, เบสแน่น)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("preset_name_input")
            )
            OutlinedTextField(
                value = saveDesc,
                onValueChange = { saveDesc = it },
                label = { Text("รายละเอียดเพิ่มเติม (ตัวเลือก)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onSavePreset(saveName, saveDesc)
                    saveDesc = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = ObsidianVoid),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_preset_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text("บันทึกพรีเซ็ตลงเครื่อง", fontWeight = FontWeight.Bold)
            }
        }

        // 2. Share & Import Tuning Hub
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ConsolePanel)
                .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "แชร์ & นำเข้าการตั้งค่า (Share & Import)",
                style = MaterialTheme.typography.titleSmall,
                color = ElectricCyan
            )
            Text(
                text = "ส่งต่อค่าจูน EQ, Crossover, Delay และเอฟเฟกต์ทั้งหมดให้เพื่อนหรือเครื่องอื่นได้ทันที",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onShareFile,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianVoid),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_file_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" แชร์ไฟล์ .jiledsp", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onShareCodeText,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_code_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" แชร์เป็นโค้ด", style = MaterialTheme.typography.labelSmall)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onCopyShareCode() },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" คัดลอกโค้ด", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { showImportDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("import_code_button")
                ) {
                    Text("วางโค้ดนำเข้า", style = MaterialTheme.typography.labelSmall, color = PhosphorGreen)
                }
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" เปิดไฟล์", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // 3. Saved & Factory Presets Library
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ConsolePanel)
                .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "คลังพรีเซ็ตที่บันทึกไว้ (${presets.size})",
                style = MaterialTheme.typography.titleSmall,
                color = AmberBright
            )

            presets.forEach { preset ->
                val isActive = preset.name == currentPresetName
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isActive) ConsolePanelElevated else ObsidianVoid)
                        .border(1.dp, if (isActive) AmberPrimary else ConsoleBorder, RoundedCornerShape(8.dp))
                        .clickable { onLoadPreset(preset) }
                        .padding(10.dp)
                        .testTag("preset_item_${preset.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isActive) AmberBright else TextPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (preset.isFactory) AmberDim else ElectricCyan.copy(alpha = 0.18f),
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = if (preset.isFactory) "FACTORY" else "SAVED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (preset.isFactory) AmberBright else ElectricCyan
                                )
                            }
                        }
                        Text(
                            text = preset.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onTogglePin(preset) }) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = "ปักหมุดพรีเซ็ต",
                                tint = if (preset.isPinned) PhosphorGreen else TextMuted
                            )
                        }
                        if (!preset.isFactory) {
                            IconButton(onClick = { onDeletePreset(preset) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "ลบพรีเซ็ต",
                                    tint = SignalRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("นำเข้าค่าจูนเสียง (Import Preset)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "วางโค้ด JILE-DSP-v1:... หรือข้อมูล JSON ที่ได้รับจากเพื่อน",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = importInput,
                        onValueChange = { importInput = it },
                        label = { Text("Preset Code / JSON") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportText(importInput)
                        importInput = ""
                        showImportDialog = false
                    }
                ) { Text("นำเข้าและใช้งาน") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("ยกเลิก") }
            }
        )
    }
}
