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
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsolePanel
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private data class GuideTopic(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val steps: List<String>,
    val targetSection: DspSection
)

/**
 * Built-in Thai DSP Tuning User Manual with expandable modules and quick jump buttons.
 */
@Composable
fun GuideScreen(
    onNavigateSection: (DspSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val topics = remember {
        listOf(
            GuideTopic(
                id = "bt",
                title = "1. การเชื่อมต่อบลูทูธ Jile DSP",
                subtitle = "จับคู่เครื่อง DSP ในรถ ซิงค์ค่าเรียลไทม์ และบันทึกช่อง M1-M6",
                icon = Icons.Default.Bluetooth,
                steps = listOf(
                    "เปิดสวิตช์กุญแจรถเพื่อให้เครื่อง Jile DSP ทำงาน และเปิด Bluetooth บนสมาร์ทโฟน",
                    "ไปที่เมนู \"Jile BT\" แล้วกด \"อนุญาตสิทธิ์ Bluetooth\" จากนั้นกด \"สแกนหา Jile DSP\"",
                    "แตะชื่ออุปกรณ์ Jile DSP (รองรับทั้ง Classic SPP และ BLE GATT) ระบบจะซิงค์พารามิเตอร์อัตโนมัติ",
                    "หากต้องการทดลองส่งแพ็กเก็ตโดยยังไม่มีเครื่องจริง สามารถกด \"ทดสอบโปรโตคอล (Loopback)\" เพื่อดูรหัสเฟรม 0xAA 0x55 ได้ทันที",
                    "เมื่อจูนเสร็จ กด SAVE ในช่อง M1–M6 เพื่อบันทึกลงหน่วยความจำถาวรของตัวเครื่อง DSP"
                ),
                targetSection = DspSection.BLUETOOTH
            ),
            GuideTopic(
                id = "xover",
                title = "2. การตั้งค่า Crossover (HPF / LPF & Slope)",
                subtitle = "ป้องกันลำโพงขาดและแบ่งย่านความถี่ให้เสียงสะอาด",
                icon = Icons.Default.Tune,
                steps = listOf(
                    "ควรตั้งค่า Crossover ก่อนเริ่มปรับ EQ เสมอ! ใช้แถบแชนแนลด้านบนเลือกคู่ลำโพง (เช่น A-B Front หรือ G-H SUB)",
                    "HP Filter (High-Pass): ตัดเสียงเบสต่ำออกจากลำโพงเสียงกลาง/แหลม เช่น ลำโพงประตูตั้งไว้ที่ 70–90 Hz Slope 12–18 dB/Oct ส่วนทวีตเตอร์ตั้ง 2,500 Hz ขึ้นไป",
                    "LP Filter (Low-Pass): ตัดเสียงแหลมออกจากซับวูฟเฟอร์ เช่น ตั้งไว้ที่ 70–85 Hz Slope 24 dB/Oct แบบ Linkwitz-Riley",
                    "ประเภทฟิลเตอร์: Linkwitz-Riley ให้จุดตัดเนียนเรียบที่ -6dB, Butterworth ตอบสนองแบนราบที่ -3dB, Bessel ให้เฟสที่นุ่มนวล"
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
                    "ค่า Q คือความแคบของย่านความถี่: Q สูง (4.0–12.0) ใช้เจาะลดเสียงก้องหรือเสียงบาดหูเฉพาะจุด; Q ต่ำ (0.7–1.4) ใช้ปรับโทนรวมอย่างนุ่มนวล",
                    "ปุ่มจุดไฟสีเขียว/แดงใต้เฟดเดอร์ ใช้เปิด/ปิดแบนด์นั้นชั่วคราวเพื่อเทียบเสียง (A/B Test) และปุ่ม PASS ใช้บายพาส EQ ทั้งแชนแนล",
                    "สามารถเปิดเล่นเพลง Demo Track, Pink Noise หรือเลือกไฟล์เพลงจากมือถือด้านบนเพื่อฟังเสียง DSP จริงพร้อมกราฟ RTA"
                ),
                targetSection = DspSection.EQ
            ),
            GuideTopic(
                id = "delay",
                title = "4. Time Alignment (Delay) & Phase 0°/180°",
                subtitle = "ดึงเวทีเสียงนักร้องมาอยู่ตรงกลางหน้าคอนโซลคนขับ",
                icon = Icons.Default.Timer,
                steps = listOf(
                    "วัดระยะห่างจากลำโพงแต่ละดอกถึงศีรษะคนขับ (หน่วย cm หรือ inch) แล้วเลื่อนสไลเดอร์ในหน้า Delay",
                    "กดปุ่ม \"คำนวณ Auto Delay\" แอพจะคำนวณหน่วงเวลาให้ลำโพงที่ใกล้หูมากกว่าเพื่อให้คลื่นเสียงจากทุกดอกมาถึงพร้อมกัน",
                    "หากเสียงเบสบางหรือไม่กลมกลืนกับลำโพงหน้า ให้ลองกดสลับ Phase 0° (+) / 180° (-) ที่แชนแนลซับวูฟเฟอร์ G-H แล้วฟังความแน่นของหัวเบส"
                ),
                targetSection = DspSection.DELAY
            ),
            GuideTopic(
                id = "fx",
                title = "5. มิกเซอร์ & เอฟเฟกต์เสียงเรียลไทม์",
                subtitle = "Dynamic Bass, Compressor, Reverb และ Stereo Width",
                icon = Icons.Default.Speaker,
                steps = listOf(
                    "ปรับ Volume แยกแต่ละแชนแนล (A–H) เพื่อบาลานซ์ความดังระหว่างทวีตเตอร์ เสียงกลาง ลำโพงหลัง และซับวูฟเฟอร์",
                    "Dynamic Bass: เพิ่มความอิ่มแน่นให้ย่านต่ำ 75 Hz โดยไม่ทำให้เสียงกลางขุ่น",
                    "Compressor / Limiter: ป้องกันสัญญาณพีคแตกพร่าขณะเปิดดัง ตั้ง At.Time (Attack) เร็วเพื่อคุมหัวเสียง และ Re.Time (Release) เพื่อความลื่นไหล",
                    "Reverb & Stereo Width: จำลองบรรยากาศห้องคอนเสิร์ตและขยายความกว้างของเวทีเสียงสเตอริโอแบบเรียลไทม์"
                ),
                targetSection = DspSection.MIXER_FX
            ),
            GuideTopic(
                id = "share",
                title = "6. การบันทึกและแชร์ค่าปรับแต่งให้ผู้อื่น",
                subtitle = "บันทึกพรีเซ็ต ปักหมุดแถบด่วน และส่งไฟล์ .jiledsp",
                icon = Icons.Default.Share,
                steps = listOf(
                    "ไปที่แท็บ \"Presets\" ตั้งชื่อพรีเซ็ตแล้วกด \"บันทึกพรีเซ็ตลงเครื่อง\" ค่าจะถูกเก็บไว้ถาวรพร้อมใช้งานซ้ำได้ตลอด",
                    "กดไอคอนเข็มหมุด (Pin) เพื่อนำพรีเซ็ตโปรดไปแสดงเป็นปุ่มสลับด่วนบนแถบด้านบนสุด",
                    "กด \"แชร์ไฟล์ .jiledsp\" หรือ \"แชร์เป็นโค้ด\" เพื่อส่งค่าจูนทั้งหมดผ่าน LINE / Messenger / อีเมล ให้เพื่อนนำไปกด Import ใช้งานได้ทันที"
                ),
                targetSection = DspSection.PRESETS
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
                .background(ConsolePanel)
                .border(1.dp, AmberPrimary, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "คู่มือการใช้งานเบื้องต้น Jile DSP Tune",
                style = MaterialTheme.typography.titleMedium,
                color = AmberBright
            )
            Text(
                text = "ลำดับการจูนเสียงมาตรฐาน: 1. เชื่อมต่อ Jile BT -> 2. ตั้ง Crossover -> 3. ปรับ Delay/Phase -> 4. จูน EQ 10 แบนด์ -> 5. ปรับ FX & บันทึกพรีเซ็ต",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        topics.forEach { topic ->
            val isExpanded = expandedId == topic.id
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ConsolePanel)
                    .border(1.dp, if (isExpanded) ElectricCyan else ConsoleBorder, RoundedCornerShape(10.dp))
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
                        Icon(topic.icon, contentDescription = null, tint = if (isExpanded) ElectricCyan else AmberBright)
                        Column {
                            Text(topic.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(topic.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }

                AnimatedVisibility(visible = isExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        topic.steps.forEach { step ->
                            Text(
                                text = "• $step",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ObsidianVoid, RoundedCornerShape(6.dp))
                                    .padding(8.dp)
                            )
                        }
                        Button(
                            onClick = { onNavigateSection(topic.targetSection) },
                            colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen, contentColor = ObsidianVoid),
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
