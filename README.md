# Jile DSP Tune

แอพพลิเคชัน Android (Kotlin + Jetpack Compose + Material 3) สำหรับปรับจูนระบบเสียงรถยนต์และสตูดิโอแบบเรียลไทม์ รองรับการทำงานทั้ง **แนวตั้ง (Portrait)** และ **แนวนอน (Landscape)** พร้อมระบบเชื่อมต่อบลูทูธ **Jile DSP**

## ความสามารถหลัก (Features)

- **10-Band Parametric & Graphic EQ (PEQ/GEQ):** กราฟ Frequency Response (20 Hz – 20 kHz) แบบ Interactive ลากจุดบนกราฟได้โดยตรง พร้อมกราฟ Live 32-Band RTA Spectrum, ปรับ `Fre`, `Q`, `Gain`, `Peak/LowShelf/HighShelf`, `PASS` (Bypass), `RST` (Reset), `ALL ON/OFF` และ `REORDER`
- **Multi-Slope Crossover Matrix (8 Channels A–H):** รองรับ `HP Filter` และ `LP Filter` แบบ `Butterworth`, `Linkwitz-Riley`, `Bessel` ความชัน `OFF` และ `6` ถึง `48 dB/Oct` พร้อมระบบเชื่อมคู่ (`Link 1-2 / 3-4 / 5-6 / 7-8`) และ `Grouping (Front / Rear / Bass / All)`
- **Time Alignment & Polarity:** แผนผังห้องโดยสารรถ (RHD Stage), คำนวณ Auto Delay จากระยะห่างลำโพง (`MS / CM / INCH`) และสลับ `Phase 0° / 180°`
- **Real-Time Audio DSP & FX Engine:** ประมวลผลเสียง PCM 44.1 kHz แบบเรียลไทม์ (Biquad Double-Precision + Delay Ring Buffer + Schroeder Reverb + Mid/Side Stereo Widener + Dynamic Compressor/Limiter + Dynamic Bass) เล่นได้ทั้ง Demo Track, Pink Noise, Sine Sweep 20Hz–20kHz, Sub Bass Pulse หรือเลือกไฟล์เสียงจากเครื่อง
- **Save, Reuse & Share Presets:** บันทึกค่าการจูนลงฐานข้อมูล Room ในเครื่อง ปักหมุดแถบสลับด่วน และแชร์ออกเป็นไฟล์ `.jiledsp` หรือโค้ดข้อความ `JILE-DSP-v1:...` เพื่อส่งต่อและ Import ใช้งานข้ามเครื่องได้
- **Jile Bluetooth Communication:** รองรับการสแกนและเชื่อมต่อทั้ง Classic SPP (RFCOMM) และ BLE GATT พร้อมเฟรมโปรโตคอล `0xAA 0x55`, Auto-Sync เรียลไทม์, ช่องบันทึกฮาร์ดแวร์ `M1–M6` และโหมดทดสอบโปรโตคอล Loopback
- **คู่มือการใช้งานเบื้องต้นในแอป:** คู่มือภาษาไทยแบบทีละขั้นตอนพร้อมปุ่มลัดไปยังแต่ละหน้าจูนเสียง

## โครงสร้างโปรเจกต์ (Project Structure)

- `app/src/main/java/com/example/dsp/` — `DspModels.kt`, `BiquadMath.kt`, `RealTimeDspEngine.kt`
- `app/src/main/java/com/example/bluetooth/` — `JileProtocol.kt`, `JileBluetoothManager.kt`
- `app/src/main/java/com/example/data/` — `PresetDatabase.kt` (Room), `DspJsonCodec.kt`, `PresetShareHelper.kt`
- `app/src/main/java/com/example/ui/` — `DspViewModel.kt`, `DspConsoleApp.kt`, `components/`, `screens/`

## การ Build & Run จาก GitHub

### 1. เตรียม Debug Keystore (สำหรับเครื่อง Local / CI)
โปรเจกต์ใช้ `debug.keystore` ที่ถูกเข้ารหัสเก็บไว้ใน `debug.keystore.base64` ให้ถอดรหัสก่อน build:

```bash
base64 -d debug.keystore.base64 > debug.keystore
```

*(บน Windows PowerShell: `[IO.File]::WriteAllBytes("debug.keystore", [Convert]::FromBase64String((Get-Content debug.keystore.base64 -Raw)))`)*

### 2. ดาวน์โหลดไฟล์ APK จาก GitHub เพื่อติดตั้งบนมือถือ
1. กดเข้าไปที่แท็บ **Actions** บนหน้า GitHub Repository ของคุณ
2. เลือก Workflow ล่าสุด (**Android CI & APK Release**) ที่ทำงานเสร็จแล้ว
3. เลื่อนลงไปด้านล่างที่หัวข้อ **Artifacts** แล้วกดดาวน์โหลด **`Jile-DSP-Tune-APK`** (แตกไฟล์ ZIP จะได้ **`Jile-DSP-Tune.apk`** นำไปติดตั้งบนสมาร์ทโฟน Android ได้ทันที)
4. *(ทางเลือก)* หากต้องการสร้างลิงก์ดาวน์โหลดตรงในหน้า **Releases** ให้สร้าง Tag เช่น `v1.0.0` แล้ว Push (`git tag v1.0.0 && git push origin v1.0.0`) ระบบจะแนบไฟล์ `.apk` ให้อัตโนมัติ

### 3. ทดสอบและ Build APK ด้วยตนเอง (Local CLI)
```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

ไฟล์ APK จะถูกสร้างที่ `app/build/outputs/apk/debug/app-debug.apk`

### 4. เปิดใน Android Studio
1. Clone repository แล้วรันคำสั่งถอดรหัส `debug.keystore` ด้านบน
2. เปิดโฟลเดอร์โปรเจกต์ใน Android Studio (JDK 21 / Android SDK 36)
3. กด Sync Gradle และ Run บนสมาร์ทโฟนหรือ Emulator
