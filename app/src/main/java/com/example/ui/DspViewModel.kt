package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bluetooth.BluetoothUiState
import com.example.bluetooth.BtConnectionState
import com.example.bluetooth.DiscoveredBtDevice
import com.example.bluetooth.JileBluetoothManager
import com.example.bluetooth.JileProtocol
import com.example.data.AppDatabase
import com.example.data.DspJsonCodec
import com.example.data.PresetEntity
import com.example.data.PresetRepository
import com.example.data.PresetShareHelper
import com.example.dsp.AudioSource
import com.example.dsp.AudioTelemetry
import com.example.dsp.DelayUnit
import com.example.dsp.DspChannel
import com.example.dsp.DspConfiguration
import com.example.dsp.EqFilterShape
import com.example.dsp.EqMode
import com.example.dsp.FilterSlope
import com.example.dsp.FilterType
import com.example.dsp.MasterEffects
import com.example.dsp.RealTimeDspEngine
import com.example.dsp.RtaSmoothing
import com.example.dsp.SpectrumSource
import com.example.dsp.defaultEqBands
import com.example.ui.theme.DspThemeId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class DspSection(val titleTh: String, val shortLabel: String) {
    EQ("EQ 10 แบนด์", "EQ"),
    CROSSOVER("ครอสโอเวอร์ 2.1", "X-Over"),
    DELAY("ดีเลย์ & เฟส 2.1", "Delay"),
    MIXER_FX("เอาต์พุต 2.1 & FX", "FX/2.1"),
    SETTINGS("ตั้งค่า & ธีม", "ตั้งค่า"),
    PRESETS("บันทึก & แชร์ค่าจูน", "Presets"),
    BLUETOOTH("บลูทูธ (ปรกติ & Jile)", "Bluetooth"),
    GUIDE("คู่มือการใช้งาน", "คู่มือ")
}

class DspViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("jile_dsp_prefs", Context.MODE_PRIVATE)
    private val db = AppDatabase.getInstance(application)
    private val presetRepo = PresetRepository(db.presetDao())
    val dspEngine = RealTimeDspEngine(application)
    val btManager = JileBluetoothManager(application)

    private val _themeId = MutableStateFlow(loadSavedTheme())
    val themeId: StateFlow<DspThemeId> = _themeId.asStateFlow()

    private val _showRta = MutableStateFlow(prefs.getBoolean("show_rta", true))
    val showRta: StateFlow<Boolean> = _showRta.asStateFlow()

    private val _spectrumSource = MutableStateFlow(loadSavedSpectrumSource())
    val spectrumSource: StateFlow<SpectrumSource> = _spectrumSource.asStateFlow()

    private val _rtaGainDb = MutableStateFlow(prefs.getFloat("rta_gain_db", 6f))
    val rtaGainDb: StateFlow<Float> = _rtaGainDb.asStateFlow()

    private val _rtaSmoothing = MutableStateFlow(loadSavedRtaSmoothing())
    val rtaSmoothing: StateFlow<RtaSmoothing> = _rtaSmoothing.asStateFlow()

    private val _rtaDspWeighted = MutableStateFlow(prefs.getBoolean("rta_dsp_weighted", true))
    val rtaDspWeighted: StateFlow<Boolean> = _rtaDspWeighted.asStateFlow()

    private val _config = MutableStateFlow(DspConfiguration())
    val config: StateFlow<DspConfiguration> = _config.asStateFlow()

    private val _selectedChannelId = MutableStateFlow(0) // 0=L, 1=R, 2=SUB
    val selectedChannelId: StateFlow<Int> = _selectedChannelId.asStateFlow()

    private val _selectedBandIndex = MutableStateFlow(0)
    val selectedBandIndex: StateFlow<Int> = _selectedBandIndex.asStateFlow()

    private val _soloAudition = MutableStateFlow(false)
    val soloAudition: StateFlow<Boolean> = _soloAudition.asStateFlow()

    private val _activeSection = MutableStateFlow(DspSection.EQ)
    val activeSection: StateFlow<DspSection> = _activeSection.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val presets: StateFlow<List<PresetEntity>> = presetRepo.allPresets.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val telemetry: StateFlow<AudioTelemetry> = dspEngine.telemetry
    val bluetoothState: StateFlow<BluetoothUiState> = btManager.uiState

    init {
        dspEngine.updateConfiguration(_config.value, _selectedChannelId.value, _soloAudition.value)
        dspEngine.updateRtaSettings(
            enabled = _showRta.value,
            source = _spectrumSource.value,
            gainDb = _rtaGainDb.value,
            smoothing = _rtaSmoothing.value,
            dspWeighted = _rtaDspWeighted.value
        )
        viewModelScope.launch {
            presetRepo.ensureFactoryPresetsSeeded()
        }
    }

    private fun loadSavedTheme(): DspThemeId {
        val raw = prefs.getString("theme_id", DspThemeId.OBSIDIAN_AMBER.name)
        return runCatching { DspThemeId.valueOf(raw ?: "") }.getOrDefault(DspThemeId.OBSIDIAN_AMBER)
    }

    private fun loadSavedSpectrumSource(): SpectrumSource {
        val raw = prefs.getString("spectrum_source", SpectrumSource.DEVICE_MUSIC.name)
        return runCatching { SpectrumSource.valueOf(raw ?: "") }.getOrDefault(SpectrumSource.DEVICE_MUSIC)
    }

    private fun loadSavedRtaSmoothing(): RtaSmoothing {
        val raw = prefs.getString("rta_smoothing", RtaSmoothing.MEDIUM.name)
        return runCatching { RtaSmoothing.valueOf(raw ?: "") }.getOrDefault(RtaSmoothing.MEDIUM)
    }

    fun selectTheme(id: DspThemeId) {
        _themeId.value = id
        prefs.edit().putString("theme_id", id.name).apply()
        showStatus("เปลี่ยนธีมเป็น ${id.titleTh} แล้ว")
    }

    fun setShowRta(show: Boolean) {
        _showRta.value = show
        prefs.edit().putBoolean("show_rta", show).apply()
        dspEngine.updateRtaSettings(enabled = show)
    }

    fun setSpectrumSource(source: SpectrumSource) {
        _spectrumSource.value = source
        prefs.edit().putString("spectrum_source", source.name).apply()
        dspEngine.updateRtaSettings(source = source)
        showStatus("สลับสเปคตรัมเป็น: ${source.label}")
    }

    fun setRtaGainDb(gainDb: Float) {
        val clamped = gainDb.coerceIn(-12f, 24f)
        _rtaGainDb.value = clamped
        prefs.edit().putFloat("rta_gain_db", clamped).apply()
        dspEngine.updateRtaSettings(gainDb = clamped)
    }

    fun setRtaSmoothing(smoothing: RtaSmoothing) {
        _rtaSmoothing.value = smoothing
        prefs.edit().putString("rta_smoothing", smoothing.name).apply()
        dspEngine.updateRtaSettings(smoothing = smoothing)
    }

    fun setRtaDspWeighted(weighted: Boolean) {
        _rtaDspWeighted.value = weighted
        prefs.edit().putBoolean("rta_dsp_weighted", weighted).apply()
        dspEngine.updateRtaSettings(dspWeighted = weighted)
    }

    fun onAudioPermissionResult() {
        dspEngine.refreshPermissionAndStartIfEnabled()
        if (dspEngine.hasRecordAudioPermission()) {
            showStatus("อนุญาตสิทธิ์เสียงแล้ว กำลังอ่านสเปคตรัมเรียลไทม์")
        }
    }

    fun selectSection(section: DspSection) {
        _activeSection.value = section
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showStatus(msg: String) {
        _statusMessage.value = msg
    }

    fun selectChannel(channelId: Int) {
        _selectedChannelId.value = channelId.coerceIn(0, 2)
        dspEngine.updateConfiguration(_config.value, _selectedChannelId.value, _soloAudition.value)
    }

    fun selectBand(index: Int) {
        _selectedBandIndex.value = index.coerceIn(0, 9)
    }

    fun toggleSoloAudition() {
        _soloAudition.value = !_soloAudition.value
        dspEngine.updateConfiguration(_config.value, _selectedChannelId.value, _soloAudition.value)
    }

    fun toggleLinkLR() {
        _config.value = _config.value.copy(linkLR = !_config.value.linkLR)
    }

    private fun resolvedTargetIds(primaryId: Int): Set<Int> {
        return if (_config.value.linkLR && primaryId in 0..1) setOf(0, 1) else setOf(primaryId)
    }

    private fun applyChannelMutation(
        primaryId: Int = _selectedChannelId.value,
        syncPacketBuilder: ((DspChannel) -> ByteArray)? = null,
        syncLabel: String? = null,
        transform: (DspChannel) -> DspChannel
    ) {
        val targets = resolvedTargetIds(primaryId)
        val updatedChannels = _config.value.channels.map { ch ->
            if (ch.id in targets) transform(ch) else ch
        }
        _config.value = _config.value.copy(channels = updatedChannels)
        dspEngine.updateConfiguration(_config.value, _selectedChannelId.value, _soloAudition.value)

        if (syncPacketBuilder != null && btManager.uiState.value.autoSyncOnTune &&
            btManager.uiState.value.connectionState == BtConnectionState.CONNECTED
        ) {
            updatedChannels.filter { it.id in targets }.forEach { ch ->
                btManager.sendPacket(syncPacketBuilder(ch), syncLabel)
            }
        }
    }

    // --- EQ Controls ---

    fun updateEqBand(
        bandIdx: Int,
        freqHz: Float? = null,
        q: Float? = null,
        gainDb: Float? = null,
        shape: EqFilterShape? = null,
        enabled: Boolean? = null
    ) {
        applyChannelMutation(
            syncPacketBuilder = { ch -> JileProtocol.peqBandPacket(ch.id, ch.eqBands[bandIdx]) },
            syncLabel = "PEQ B${bandIdx + 1}"
        ) { ch ->
            val updatedBands = ch.eqBands.mapIndexed { idx, band ->
                if (idx == bandIdx) {
                    band.copy(
                        freqHz = (freqHz ?: band.freqHz).coerceIn(16f, 20000f),
                        q = (q ?: band.q).coerceIn(0.4f, 16f),
                        gainDb = (gainDb ?: band.gainDb).coerceIn(-18f, 18f),
                        shape = shape ?: band.shape,
                        enabled = enabled ?: band.enabled
                    )
                } else band
            }
            ch.copy(eqBands = updatedBands)
        }
    }

    fun toggleEqMode() {
        applyChannelMutation { ch ->
            val nextMode = if (ch.eqMode == EqMode.PEQ) EqMode.GEQ else EqMode.PEQ
            ch.copy(eqMode = nextMode)
        }
    }

    fun toggleEqBypass() {
        applyChannelMutation { ch -> ch.copy(eqBypass = !ch.eqBypass) }
    }

    fun resetChannelEq() {
        applyChannelMutation { ch ->
            ch.copy(eqBands = defaultEqBands(), eqBypass = false)
        }
        if (btManager.uiState.value.connectionState == BtConnectionState.CONNECTED) {
            btManager.sendFullSync(_config.value)
        }
        showStatus("รีเซ็ต EQ เรียบร้อยแล้ว")
    }

    fun setAllBandsEnabled(enabled: Boolean) {
        applyChannelMutation { ch ->
            ch.copy(eqBands = ch.eqBands.map { it.copy(enabled = enabled) })
        }
    }

    fun reorderEqBandsByFrequency() {
        applyChannelMutation { ch ->
            val sorted = ch.eqBands.sortedBy { it.freqHz }.mapIndexed { idx, band ->
                band.copy(index = idx + 1)
            }
            ch.copy(eqBands = sorted)
        }
        showStatus("จัดเรียงแบนด์ EQ ตามความถี่แล้ว")
    }

    // --- 2.1 Crossover Controls ---

    fun updateCrossover(
        channelId: Int = _selectedChannelId.value,
        hpFreqHz: Float? = null,
        hpType: FilterType? = null,
        hpSlope: FilterSlope? = null,
        lpFreqHz: Float? = null,
        lpType: FilterType? = null,
        lpSlope: FilterSlope? = null
    ) {
        applyChannelMutation(
            primaryId = channelId,
            syncPacketBuilder = { ch -> JileProtocol.crossoverPacket(ch.id, ch.crossover) },
            syncLabel = "X-Over"
        ) { ch ->
            val x = ch.crossover
            ch.copy(
                crossover = x.copy(
                    hpFreqHz = (hpFreqHz ?: x.hpFreqHz).coerceIn(16f, 20000f),
                    hpType = hpType ?: x.hpType,
                    hpSlope = hpSlope ?: x.hpSlope,
                    lpFreqHz = (lpFreqHz ?: x.lpFreqHz).coerceIn(16f, 20000f),
                    lpType = lpType ?: x.lpType,
                    lpSlope = lpSlope ?: x.lpSlope
                )
            )
        }
    }

    // --- 2.1 Time Alignment & Polarity ---

    fun setDelayUnit(unit: DelayUnit) {
        _config.value = _config.value.copy(delayUnit = unit)
    }

    fun updateChannelDelay(
        channelId: Int,
        distanceCm: Float? = null,
        additionalDelayMs: Float? = null,
        phaseInverted: Boolean? = null
    ) {
        val updatedChannels = _config.value.channels.map { ch ->
            if (ch.id == channelId) {
                val d = ch.delay
                ch.copy(
                    delay = d.copy(
                        distanceCm = (distanceCm ?: d.distanceCm).coerceIn(0f, 600f),
                        additionalDelayMs = (additionalDelayMs ?: d.additionalDelayMs).coerceIn(0f, 25f),
                        phaseInverted = phaseInverted ?: d.phaseInverted
                    )
                )
            } else ch
        }
        _config.value = _config.value.copy(channels = updatedChannels)
        dspEngine.updateConfiguration(_config.value, _selectedChannelId.value, _soloAudition.value)

        if (btManager.uiState.value.autoSyncOnTune &&
            btManager.uiState.value.connectionState == BtConnectionState.CONNECTED
        ) {
            updatedChannels.getOrNull(channelId)?.let { ch ->
                btManager.sendPacket(JileProtocol.delayPhasePacket(ch.id, ch.delay), "Delay ${ch.code}")
            }
        }
    }

    fun autoCalculateTimeAlignmentFromDistances() {
        val channels = _config.value.channels
        val maxDist = channels.maxOfOrNull { it.delay.distanceCm } ?: 0f
        if (maxDist <= 1f) {
            showStatus("กรุณากำหนดระยะห่างลำโพง (cm) ก่อนคำนวณอัตโนมัติ")
            return
        }
        val updated = channels.map { ch ->
            val diffCm = (maxDist - ch.delay.distanceCm).coerceAtLeast(0f)
            val delayMs = ((diffCm / 34.3f) * 100f).roundToInt() / 100f
            ch.copy(delay = ch.delay.copy(additionalDelayMs = delayMs.coerceIn(0f, 25f)))
        }
        _config.value = _config.value.copy(channels = updated)
        dspEngine.updateConfiguration(_config.value, _selectedChannelId.value, _soloAudition.value)
        if (btManager.uiState.value.connectionState == BtConnectionState.CONNECTED) {
            updated.forEach { ch ->
                btManager.sendPacket(JileProtocol.delayPhasePacket(ch.id, ch.delay), "Auto TA ${ch.code}")
            }
        }
        showStatus("คำนวณ Time Alignment 2.1 (L / R / SUB) เรียบร้อยแล้ว")
    }

    // --- 2.1 Channel Outputs & Master Effects ---

    fun updateChannelOutput(channelId: Int, levelDb: Float? = null, muted: Boolean? = null) {
        applyChannelMutation(
            primaryId = channelId,
            syncPacketBuilder = { ch -> JileProtocol.channelOutputPacket(ch) },
            syncLabel = "Out 2.1"
        ) { ch ->
            ch.copy(
                levelDb = (levelDb ?: ch.levelDb).coerceIn(-60f, 6f),
                muted = muted ?: ch.muted
            )
        }
    }

    fun updateMasterEffects(transform: (MasterEffects) -> MasterEffects) {
        val nextFx = transform(_config.value.effects)
        _config.value = _config.value.copy(effects = nextFx)
        dspEngine.updateConfiguration(_config.value, _selectedChannelId.value, _soloAudition.value)

        if (btManager.uiState.value.autoSyncOnTune &&
            btManager.uiState.value.connectionState == BtConnectionState.CONNECTED
        ) {
            btManager.sendPacket(JileProtocol.masterPacket(nextFx), "Master")
            btManager.sendPacket(JileProtocol.effectsPacket(nextFx), "FX")
        }
    }

    fun selectAudioSource(source: AudioSource) {
        updateMasterEffects { it.copy(inputSource = source) }
        showStatus("เปลี่ยนอินพุต Jile DSP เป็น ${source.label}")
    }

    // --- Presets Save, Load, Share & Import ---

    fun loadPreset(entity: PresetEntity) {
        DspJsonCodec.fromJsonString(entity.configJson).onSuccess { decoded ->
            _config.value = decoded.copy(presetId = entity.id, presetName = entity.name)
            dspEngine.updateConfiguration(_config.value, _selectedChannelId.value, _soloAudition.value)
            if (btManager.uiState.value.autoSyncOnTune &&
                btManager.uiState.value.connectionState == BtConnectionState.CONNECTED
            ) {
                btManager.sendFullSync(_config.value)
            }
            showStatus("โหลดพรีเซ็ต \"${entity.name}\" แล้ว")
        }.onFailure {
            showStatus("ไฟล์พรีเซ็ตเสียหาย: ${it.localizedMessage}")
        }
    }

    fun savePreset(name: String, description: String, overwriteId: Long = 0L) {
        viewModelScope.launch {
            val savedId = presetRepo.savePreset(
                name = name,
                description = description,
                config = _config.value,
                existingId = overwriteId,
                isPinned = true
            )
            _config.value = _config.value.copy(
                presetId = savedId,
                presetName = name.trim().ifEmpty { "My 2.1 Setup" }
            )
            showStatus("บันทึกการตั้งค่า \"${_config.value.presetName}\" เรียบร้อย")
        }
    }

    fun togglePinPreset(entity: PresetEntity) {
        viewModelScope.launch { presetRepo.togglePin(entity.id, !entity.isPinned) }
    }

    fun deletePreset(entity: PresetEntity) {
        viewModelScope.launch {
            presetRepo.deletePreset(entity.id)
            showStatus("ลบพรีเซ็ต \"${entity.name}\" แล้ว")
        }
    }

    fun sharePresetAsCodeText() {
        PresetShareHelper.sharePresetTextAndCode(getApplication(), _config.value)
    }

    fun copyShareCode(): String {
        val code = PresetShareHelper.copyShareCodeToClipboard(getApplication(), _config.value)
        showStatus("คัดลอกโค้ดแชร์แล้ว (${code.length} ตัวอักษร)")
        return code
    }

    fun sharePresetAsFile() {
        PresetShareHelper.sharePresetFile(getApplication(), _config.value).onFailure {
            showStatus("แชร์ไฟล์ไม่สำเร็จ: ${it.localizedMessage}")
        }
    }

    fun importPresetFromText(rawText: String, saveImmediately: Boolean = true) {
        DspJsonCodec.decodeShareInput(rawText).onSuccess { imported ->
            _config.value = imported
            dspEngine.updateConfiguration(_config.value, _selectedChannelId.value, _soloAudition.value)
            if (saveImmediately) {
                savePreset(imported.presetName, "นำเข้าจากโค้ดที่แชร์")
            } else {
                showStatus("นำเข้าค่าจูน \"${imported.presetName}\" สำเร็จ")
            }
        }.onFailure {
            showStatus("นำเข้าไม่สำเร็จ: ${it.localizedMessage}")
        }
    }

    fun importPresetFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val text = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("ไม่สามารถเปิดไฟล์ได้")
                importPresetFromText(text, saveImmediately = true)
            }.onFailure {
                showStatus("อ่านไฟล์จูนไม่สำเร็จ: ${it.localizedMessage}")
            }
        }
    }

    // --- Dual Bluetooth Actions ---

    fun onBluetoothPermissionsResult() = btManager.refreshStatus()
    fun refreshStandardBtAudio() = btManager.refreshStandardBtAudioDevice()
    fun startBtScan() = btManager.startScan()
    fun stopBtScan() = btManager.stopScan()
    fun connectBtDevice(device: DiscoveredBtDevice) = btManager.connectDevice(device)
    fun startBtLoopbackTest() = btManager.startLoopbackTestMode()
    fun disconnectBt() = btManager.disconnect()
    fun setBtAutoSync(enabled: Boolean) = btManager.setAutoSync(enabled)

    fun syncAllToJileDsp() {
        if (btManager.uiState.value.connectionState == BtConnectionState.CONNECTED) {
            btManager.sendFullSync(_config.value)
            showStatus("กำลังซิงค์พารามิเตอร์ 2.1 ไปยัง Jile DSP")
        } else {
            showStatus("กรุณาเชื่อมต่อบลูทูธ Jile DSP ก่อนซิงค์")
        }
    }

    fun saveToJileHardwareSlot(slot: Int) {
        btManager.sendPacket(JileProtocol.saveSlotPacket(slot), "Save Slot $slot")
        showStatus("ส่งคำสั่งบันทึกเข้าหน่วยความจำ Jile ช่อง $slot")
    }

    fun recallFromJileHardwareSlot(slot: Int) {
        btManager.sendPacket(JileProtocol.recallSlotPacket(slot), "Recall Slot $slot")
        showStatus("ส่งคำสั่งเรียกใช้หน่วยความจำ Jile ช่อง $slot")
    }

    override fun onCleared() {
        super.onCleared()
        dspEngine.stop()
        btManager.release()
    }
}
