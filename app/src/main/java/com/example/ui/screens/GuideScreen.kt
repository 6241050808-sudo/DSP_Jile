package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.DspSection
import com.example.ui.theme.LocalDspPalette

private data class GuideTopic(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val steps: List<String>,
    val targetSection: DspSection
)

/**
 * Built-in Thai DSP Tuning User Manual for 2.1 System, Dual Bluetooth, Settings & 5 Themes.
 */
@Composable
fun GuideScreen(
    onNavigateSection: (DspSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDspPalette.current
    val topics = remember {
        listOf(
            GuideTopic(
                id = "bt",
                title = "1. การเชื่อมต่อบลูทูธ (ปรกติ A2DP & Jile DSP)",
                subtitle = "ใช้ได้ทั้งลำโพงบลูทูธทั่วไป และส่งข้อมูลจูนเข้าเครื่อง Jile DSP",
                icon = Icons.Default.Bluetooth,
                steps = listOf(
                    "บลูทูธทั่วไป (BT Audio / A2DP): กด \"ตั้งค่าบลูทูธเครื่อง\" เพื่อจับคู่กับลำโพงหรือวิทยุรถยนต์ เสียง 2.1 ที่จูนจากแอปจะถูกส่งออกทางบลูทูธแบบเรียลไทม์ทันที",
                    "บลูทูธส่งข้อมูล Jile DSP: เข้าไปที่เมนู \"ตั้งค่า -> บลูทูธ\" แล้วกด \"สแกนหา Jile / BT\" เพื่อเชื่อมต่อแบบ Classic SPP หรือ BLE GATT",
                    "หากยังไม่มีเครื่อง Jile DSP จริง สามารถกด \"ทดสอบโปรโตคอล (Loopback)\" เพื่อตรวจดูการส่งแพ็กเก็ต 0xAA 0x55 ได้ทันที",
                    "เมื่อจูนค่าเสร็จ สามารถบันทึกเข้าหน่วยความจำ M1–M6 ของตัวเครื่อง Jile DSP ได้โดยตรง"
                ),
                targetSection = DspSection.BLUETOOTH
            ),
            GuideTopic(
                id = "xover",
                title = "2. การตั้งค่าครอสโอเวอร์ระบบ 2.1 (L / R / SUB)",
                subtitle = "แบ่งย่านความถี่ระหว่างลำโพงหลักซ้าย-ขวา และซับวูฟเฟอร์",
                icon = Icons.Default.Tune,
                steps = listOf(
                    "เลือกแชนแนล L, R หรือ SUB ด้านบน (ปุ่มโซ่ Link L-R จะช่วยปรับซ้าย-ขวาพร้อมกันโดยอัตโนมัติ)",
                    "สำหรับลำโพงหลัก L / R: ตั้ง HP Filter ประมาณ 70–90 Hz Slope 12–18 dB/Oct เพื่อลดภาระเบสลึกและให้เสียงกลางชัดขึ้น",
                    "สำหรับซับวูฟเฟอร์ SUB (.1): ตั้ง HP Filter ประมาณ 25–30 Hz (Subsonic ป้องกันดอกซับพัง) และตั้ง LP Filter ประมาณ 75–90 Hz Slope 24 dB/Oct",
                    "เลือกประเภทฟิลเตอร์: Linkwitz-Riley ให้จุดตัดเนียนเรียบ, Butterworth ตอบสนองแบนราบ, Bessel ให้เฟสนุ่มนวล"
                ),
                targetSection = DspSection.CROSSOVER
            ),
            GuideTopic(
                id = "eq",
                title = "3. การจูน 10-Band Parametric EQ (PEQ)",
                subtitle = "ลากจุดบนกราฟ หรือปรับ Fre / Q / Gain อย่างละเอียด",
                icon = Icons.Default.GraphicEq,
                steps = listOf(
                    "แตะและลากหมายเลข 1–10 บนกราฟ Frequency Response เพื่อเลื่อนความถี่ (ซ้าย-ขวา) และ Gain (ขึ้น-ลง) แบบเรียลไทม์",
                    "ค่า Q คือความแคบของย่านความถี่: Q สูง (4.0–12.0) ใช้เจาะลดเสียงก้องเฉพาะจุด; Q ต่ำ (0.7–1.4) ใช้ปรับโทนรวมอย่างนุ่มนวล",
                    "ปุ่มจุดไฟเขียว/แดงใต้เฟดเดอร์ใช้เปิด/ปิดแบนด์นั้นชั่วคราวเพื่อเทียบเสียง (A/B Test) และปุ่ม PASS ใช้บายพาส EQ ทั้งแชนแนล",
                    "กราฟ RTA ด้านบนอ่านสเปคตรัมสดจาก \"เพลงที่กำลังเล่นในเครื่อง\" หรือสลับเป็น \"ไมโครโฟนมือถือโดยตรง\" พร้อมปรับความไว (Gain dB) ได้ในหน้าตั้งค่า"
                ),
                targetSection = DspSection.EQ
            ),
            GuideTopic(
                id = "delay",
                title = "4. ดีเลย์ & เฟส 2.1 (Time Alignment & Phase)",
                subtitle = "ดึงเวทีเสียง L / R และความกลมกลืนของ SUB มาที่จุดฟัง",
                icon = Icons.Default.Timer,
                steps = listOf(
                    "วัดระยะห่างจากลำโพง L, R และ SUB มายังจุดนั่งฟัง (หน่วย MS, CM หรือ INCH) แล้วเลื่อนแถบระยะห่าง",
                    "กดปุ่ม \"Auto Delay 2.1\" แอปจะคำนวณหน่วงเวลาให้ลำโพงที่ใกล้หูมากกว่าเพื่อให้เสียงจาก L, R และ SUB เดินทางมาถึงพร้อมกัน",
                    "หากหัวเบสจาก SUB ดูบางหรือไม่กลมกลืนกับ L/R ให้ลองสลับปุ่ม Phase 0° (+) / 180° (-) ที่แชนแนล SUB แล้วฟังความแน่นของเบส"
                ),
                targetSection = DspSection.DELAY
            ),
            GuideTopic(
                id = "fx",
                title = "5. เอาต์พุต 2.1 & เอฟเฟกต์เสียงเรียลไทม์",
                subtitle = "ปรับระดับ L/R/SUB, Dynamic Bass, Compressor, Reverb & Stereo Width",
                icon = Icons.Default.Speaker,
                steps = listOf(
                    "ปรับบาลานซ์ระดับเสียงแยกอิสระ 3 แชนแนล (L, R, SUB) พร้อมมิเตอร์ LED สดและปุ่ม Mute",
                    "Dynamic Bass: เพิ่มความอิ่มแน่นให้ย่านต่ำ 75 Hz โดยไม่ทำให้เสียงร้องขุ่น",
                    "Compressor / Limiter: ป้องกันสัญญาณพีคแตกพร่าขณะเปิดดัง พร้อมปรับ Attack / Release ได้ละเอียด",
                    "Reverb & Stereo Width: เพิ่มบรรยากาศห้องและความกว้างของเวทีเสียงสเตอริโอแบบเรียลไทม์"
                ),
                targetSection = DspSection.MIXER_FX
            ),
            GuideTopic(
                id = "settings_theme",
                title = "6. ตั้งค่า (Settings), 5 ธีมสวย & แชร์พรีเซ็ต",
                subtitle = "เปลี่ยนธีมสี 5 สไตล์ เลือกไฟล์เสียง และบันทึก/แชร์ค่าจูน",
                icon = Icons.Default.Palette,
                steps = listOf(
                    "ปุ่ม \"ตั้งค่า\" มุมขวาบนหรือแท็บล่างสุดรวบรวมตัวเลือกที่ไม่จำเป็นต้องวางบนหน้าหลักเพื่อให้หน้าจอจูนสะอาดตา",
                    "สามารถเปลี่ยนธีมหน้าจอได้ 5 สไตล์: Obsidian Amber, Cyber Neon Cyan, Emerald Matrix, Crimson Carbon และ Pearl Studio Light",
                    "เข้าเมนู \"บันทึก & แชร์ค่าจูน\" เพื่อบันทึกพรีเซ็ตลงเครื่อง ปักหมุด หรือแชร์ไฟล์ .jiledsp / โค้ดให้เพื่อนใช้งานต่อได้ทันที"
                ),
                targetSection = DspSection.SETTINGS
            )
        )
    }

    var expandedId by remember { mutableStateOf("bt") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel)
                .border(1.dp, palette.primary, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "คู่มือการใช้งาน Jile DSP Tune (ระบบ 2.1)",
                style = MaterialTheme.typography.titleMedium,
                color = palette.primaryBright,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "ลำดับการจูนแนะนำ: 1. เชื่อมบลูทูธ -> 2. ตั้ง Crossover 2.1 -> 3. ปรับ Delay/Phase -> 4. จูน EQ 10 แบนด์ -> 5. ปรับ FX & บันทึกพรีเซ็ต",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }

        topics.forEach { topic ->
            val isExpanded = expandedId == topic.id
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.panel)
                    .border(1.dp, if (isExpanded) palette.tertiary else palette.border, RoundedCornerShape(10.dp))
                    .clickable { expandedId = if (isExpanded) "" else topic.id }
                    .padding(12.dp)
                    .testTag("guide_topic_${topic.id}"),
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
                        Icon(topic.icon, contentDescription = null, tint = if (isExpanded) palette.tertiary else palette.primaryBright)
                        Column {
                            Text(topic.title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text(topic.subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                    }
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = palette.textSecondary
                    )
                }

                AnimatedVisibility(visible = isExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        topic.steps.forEach { step ->
                            Text(
                                text = "• $step",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.background, RoundedCornerShape(6.dp))
                                    .padding(8.dp)
                            )
                        }
                        Button(
                            onClick = { onNavigateSection(topic.targetSection) },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.secondary, contentColor = palette.background),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("ไปยังหน้า ${topic.targetSection.shortLabel} ทันที", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
