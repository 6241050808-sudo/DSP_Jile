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
import com.example.ui.theme.LocalDspPalette

/**
 * Preset Manager & Sharing Screen using active theme palette.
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
    val palette = LocalDspPalette.current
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
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "บันทึกค่าการปรับแต่งเสียง 2.1 (Save Preset)",
                style = MaterialTheme.typography.titleSmall,
                color = palette.primaryBright
            )
            OutlinedTextField(
                value = saveName,
                onValueChange = { saveName = it },
                label = { Text("ชื่อพรีเซ็ต (เช่น 2.1 SQ, เบสแน่น)") },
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
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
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
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "แชร์ & นำเข้าการตั้งค่า (Share & Import)",
                style = MaterialTheme.typography.titleSmall,
                color = palette.tertiary
            )
            Text(
                text = "ส่งต่อค่าจูน EQ 2.1, Crossover, Delay และเอฟเฟกต์ทั้งหมดให้เพื่อนหรือเครื่องอื่นได้ทันที",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onShareFile,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.tertiary, contentColor = palette.background),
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
                    Text("วางโค้ดนำเข้า", style = MaterialTheme.typography.labelSmall, color = palette.secondary)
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
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "คลังพรีเซ็ตที่บันทึกไว้ (${presets.size})",
                style = MaterialTheme.typography.titleSmall,
                color = palette.primaryBright
            )

            presets.forEach { preset ->
                val isActive = preset.name == currentPresetName
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isActive) palette.panelElevated else palette.background)
                        .border(1.dp, if (isActive) palette.primary else palette.border, RoundedCornerShape(8.dp))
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
                                color = if (isActive) palette.primaryBright else palette.textPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (preset.isFactory) palette.primaryDim else palette.tertiaryDim,
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = if (preset.isFactory) "FACTORY" else "SAVED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (preset.isFactory) palette.primaryBright else palette.tertiary
                                )
                            }
                        }
                        Text(
                            text = preset.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onTogglePin(preset) }) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = "ปักหมุดพรีเซ็ต",
                                tint = if (preset.isPinned) palette.secondary else palette.textMuted
                            )
                        }
                        if (!preset.isFactory) {
                            IconButton(onClick = { onDeletePreset(preset) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "ลบพรีเซ็ต",
                                    tint = palette.danger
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
                        color = palette.textSecondary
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
