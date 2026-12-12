package com.example.ui

import android.app.Application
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
import com.example.dsp.ChannelGroupMode
import com.example.dsp.DelayUnit
import com.example.dsp.DspChannel
import com.example.dsp.DspConfiguration
import com.example.dsp.EqBand
import com.example.dsp.EqFilterShape
import com.example.dsp.EqMode
import com.example.dsp.FilterSlope
import com.example.dsp.FilterType
import com.example.dsp.MasterEffects
import com.example.dsp.RealTimeDspEngine
import com.example.dsp.defaultEqBands
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class DspSection(val titleTh: String, val shortLabel: String) {
    EQ("พาราเมตริก EQ 10 แบนด์", "EQ"),
    CROSSOVER("ครอสโอเวอร์ HP/LP", "X-Over"),
    DELAY("ไทม์อะไลเมนต์ & เฟส", "Delay"),
    MIXER_FX("มิกเซอร์ & เอฟเฟกต์", "FX/Mix"),
    PRESETS("บันทึก & แชร์ค่าจูน", "Presets"),
    BLUETOOTH("บลูทูธ Jile DSP", "Jile BT"),
    GUIDE("คู่มือการใช้งาน", "คู่มือ")
}

class DspViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val presetRepo = PresetRepository(db.presetDao())
    val dspEngine = RealTimeDspEngine(application)
    val btManager = JileBluetoothManager(application)

    private val _config = MutableStateFlow(DspConfiguration())
    val config: StateFlow<DspConfiguration> = _config.asStateFlow()

    private val _selectedChannelId = MutableStateFlow(0)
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
        viewModelScope.launch {
            presetRepo.ensureFactoryPresetsSeeded()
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
        _selectedChannelId.value = channelId.coerceIn(0, 7)
        dspEngine.updateConfiguration(_config.value, _selectedChannelId.value, _soloAudition.value)
    }

    fun selectBand(index: Int) {
        _selectedBandIndex.value = index.coerceIn(0, 9)
    }

    fun toggleSoloAudition() {
        _soloAudition.value = !_soloAudition.value
        dspEngine.updateConfiguration(_config.value, _selectedChannelId.value, _soloAudition.value)
    }

    fun togglePairLink(pairIndex: Int) {
        val current = _config.value.linkedPairs
        val next = if (pairIndex in current) current - pairIndex else current + pairIndex
        _config.value = _config.value.copy(linkedPairs = next)
    }

    fun setGroupMode(group: ChannelGroupMode) {
        val next = if (_config.value.activeGroup == group) ChannelGroupMode.NONE else group
        _config.value = _config.value.copy(activeGroup = next)
    }

    /**
     * Resolves which channel IDs should be updated together based on Grouping or Pair Linking.
     */
    private fun resolvedTargetIds(primaryId: Int, includeGrouping: Boolean = true): Set<Int> {
        val cfg = _config.value
        if (includeGrouping) {
            when (cfg.activeGroup) {
                ChannelGroupMode.FRONT -> if (primaryId in 0..3) return setOf(0, 1, 2, 3)
                ChannelGroupMode.REAR -> if (primaryId in 4..5) return setOf(4, 5)
                ChannelGroupMode.BASS -> if (primaryId in 6..7) return setOf(6, 7)
                ChannelGroupMode.ALL -> return (0..7).toSet()
                ChannelGroupMode.NONE -> Unit
            }
        }
        val ch = cfg.channels.getOrNull(primaryId) ?: return setOf(primaryId)
        if (ch.pairIndex in cfg.linkedPairs) {
            val base = ch.pairIndex * 2
            return setOf(base, base + 1).filter { it in cfg.channels.indices }.toSet()
        }
        return setOf(primaryId)
    }

    private fun applyChannelMutation(
        primaryId: Int = _selectedChannelId.value,
        includeGrouping: Boolean = true,
        syncPacketBuilder: ((DspChannel) -> ByteArray)? = null,
        syncLabel: String? = null,
        transform: (DspChannel) -> DspChannel
    ) {
        val targets = resolvedTargetIds(primaryId, includeGrouping)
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
        showStatus("รีเซ็ต EQ แชนแนลเรียบร้อยแล้ว")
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

    // --- Crossover Controls ---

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

    // --- Time Alignment & Polarity ---

    fun setDelayUnit(unit: DelayUnit) {
        _config.value = _config.value.copy(delayUnit = unit)
    }

    fun updateChannelDelay(
        channelId: Int,
        distanceCm: Float? = null,
        additionalDelayMs: Float? = null,
        phaseInverted: Boolean? = null
    ) {
        // Delay is independent per physical speaker position (do not mirror L/R distances)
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
                btManager.sendPacket(JileProtocol.delayPhasePacket(ch.id, ch.delay), "Delay Ch ${ch.code}")
            }
        }
    }

    /**
     * Standard Car Audio Time Alignment calculator:
     * Finds the farthest speaker distance and adds additional delay to closer speakers
     * so all sound waves arrive simultaneously at the driver's listening position.
     */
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
        showStatus("คำนวณ Time Alignment ให้เสียงมาถึงตำแหน่งคนขับพร้อมกันแล้ว")
    }

    // --- Channel Output Mixer & Master Effects ---

    fun updateChannelOutput(channelId: Int, levelDb: Float? = null, muted: Boolean? = null) {
        applyChannelMutation(
            primaryId = channelId,
            includeGrouping = true,
            syncPacketBuilder = { ch -> JileProtocol.channelOutputPacket(ch) },
            syncLabel = "Out Ch"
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

    // --- Real-Time Audio Player ---

    fun toggleAudioPlayback() {
        dspEngine.togglePlayback()
    }

    fun selectAudioSource(source: AudioSource) {
        updateMasterEffects { it.copy(inputSource = source) }
        if (source.isInternalPlayback && !telemetry.value.isPlaying) {
            dspEngine.start()
        }
    }

    fun loadLocalAudioFile(uri: Uri) {
        viewModelScope.launch {
            dspEngine.loadAudioFile(uri).onSuccess { name ->
                updateMasterEffects { it.copy(inputSource = AudioSource.AUDIO_FILE) }
                showStatus("โหลดไฟล์เสียง: $name")
            }.onFailure { err ->
                showStatus("ไม่สามารถอ่านไฟล์เสียงได้: ${err.localizedMessage}")
            }
        }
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
                presetName = name.trim().ifEmpty { "My DSP Setup" }
            )
            showStatus("บันทึกการตั้งค่า \"${_config.value.presetName}\" เรียบร้อย")
        }
    }

    fun togglePinPreset(entity: PresetEntity) {
        viewModelScope.launch {
            presetRepo.togglePin(entity.id, !entity.isPinned)
        }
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

    // --- Bluetooth Jile Actions ---

    fun onBluetoothPermissionsResult() = btManager.refreshStatus()
    fun startBtScan() = btManager.startScan()
    fun stopBtScan() = btManager.stopScan()
    fun connectBtDevice(device: DiscoveredBtDevice) = btManager.connectDevice(device)
    fun startBtLoopbackTest() = btManager.startLoopbackTestMode()
    fun disconnectBt() = btManager.disconnect()
    fun setBtAutoSync(enabled: Boolean) = btManager.setAutoSync(enabled)
    fun syncAllToJileDsp() {
        if (btManager.uiState.value.connectionState == BtConnectionState.CONNECTED) {
            btManager.sendFullSync(_config.value)
            showStatus("กำลังซิงค์พารามิเตอร์ทั้งหมดไปยัง Jile DSP")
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
