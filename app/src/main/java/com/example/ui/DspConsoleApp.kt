package com.example.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bluetooth.BtConnectionState
import com.example.dsp.SpectrumSource
import com.example.ui.components.ChannelSelectorBar
import com.example.ui.components.FrequencyResponseGraph
import com.example.ui.components.MasterMeterBar
import com.example.ui.components.VerticalFader
import com.example.ui.screens.BluetoothJileScreen
import com.example.ui.screens.CrossoverScreen
import com.example.ui.screens.DelayPolarityScreen
import com.example.ui.screens.EqTuningScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.MixerEffectsScreen
import com.example.ui.screens.PresetsAndShareScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.JileDspTheme
import com.example.ui.theme.LocalDspPalette
import kotlin.math.roundToInt

@Composable
fun DspConsoleApp(
    viewModel: DspViewModel = viewModel()
) {
    val themeId by viewModel.themeId.collectAsStateWithLifecycle()
    val showRta by viewModel.showRta.collectAsStateWithLifecycle()
    val spectrumSource by viewModel.spectrumSource.collectAsStateWithLifecycle()
    val rtaGainDb by viewModel.rtaGainDb.collectAsStateWithLifecycle()
    val rtaSmoothing by viewModel.rtaSmoothing.collectAsStateWithLifecycle()
    val rtaDspWeighted by viewModel.rtaDspWeighted.collectAsStateWithLifecycle()

    val config by viewModel.config.collectAsStateWithLifecycle()
    val selectedChannelId by viewModel.selectedChannelId.collectAsStateWithLifecycle()
    val selectedBandIndex by viewModel.selectedBandIndex.collectAsStateWithLifecycle()
    val soloAudition by viewModel.soloAudition.collectAsStateWithLifecycle()
    val activeSection by viewModel.activeSection.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val btState by viewModel.bluetoothState.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var graphExpandedInPortrait by remember { mutableStateOf(true) }
    val snackbarHostState = remember { SnackbarHostState() }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.onAudioPermissionResult()
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    BackHandler(enabled = activeSection != DspSection.EQ) {
        when (activeSection) {
            DspSection.BLUETOOTH, DspSection.PRESETS, DspSection.GUIDE ->
                viewModel.selectSection(DspSection.SETTINGS)
            else -> viewModel.selectSection(DspSection.EQ)
        }
    }

    JileDspTheme(themeId = themeId) {
        val palette = LocalDspPalette.current
        val activeChannel = config.channels.getOrElse(selectedChannelId) { config.channels.first() }
        val isTuningSection = activeSection in setOf(
            DspSection.EQ, DspSection.CROSSOVER, DspSection.DELAY, DspSection.MIXER_FX
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
        ) {
            val isLandscapeOrWide = maxWidth > maxHeight && maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = palette.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!isLandscapeOrWide) {
                        PortraitBottomBar(
                            activeSection = activeSection,
                            onSelectSection = viewModel::selectSection
                        )
                    }
                }
            ) { innerPadding ->
                if (isLandscapeOrWide) {
                    // --- LANDSCAPE / TABLET PRO 2.1 LAYOUT ---
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        LandscapeNavRail(
                            activeSection = activeSection,
                            isBtConnected = btState.connectionState == BtConnectionState.CONNECTED ||
                                btState.activeAudioBtDeviceName != null,
                            onSelectSection = viewModel::selectSection
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CleanStudioTopBar(
                                presetName = config.presetName,
                                globalBypass = config.effects.globalBypass,
                                spectrumSource = spectrumSource,
                                hasAudioPermission = telemetry.hasAudioPermission,
                                isRtaActive = telemetry.isRtaActive,
                                jileConnected = btState.connectionState == BtConnectionState.CONNECTED,
                                a2dpConnectedName = btState.activeAudioBtDeviceName,
                                isOnSettings = activeSection == DspSection.SETTINGS,
                                onToggleSpectrumSource = {
                                    if (!telemetry.hasAudioPermission) {
                                        audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        val next = if (spectrumSource == SpectrumSource.DEVICE_MUSIC) {
                                            SpectrumSource.MICROPHONE
                                        } else {
                                            SpectrumSource.DEVICE_MUSIC
                                        }
                                        viewModel.setSpectrumSource(next)
                                    }
                                },
                                onOpenPresets = { viewModel.selectSection(DspSection.PRESETS) },
                                onOpenBluetooth = { viewModel.selectSection(DspSection.BLUETOOTH) },
                                onOpenSettings = {
                                    viewModel.selectSection(
                                        if (activeSection == DspSection.SETTINGS) DspSection.EQ else DspSection.SETTINGS
                                    )
                                }
                            )

                            if (isTuningSection) {
                                ChannelSelectorBar(
                                    channels = config.channels,
                                    selectedChannelId = selectedChannelId,
                                    linkLR = config.linkLR,
                                    channelLevels = telemetry.channelLevels,
                                    onSelectChannel = viewModel::selectChannel,
                                    onToggleLinkLR = viewModel::toggleLinkLR
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    when (activeSection) {
                                        DspSection.EQ -> {
                                            Row(
                                                modifier = Modifier.fillMaxSize(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .weight(0.47f)
                                                        .fillMaxHeight(),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    FrequencyResponseGraph(
                                                        channel = activeChannel,
                                                        selectedBandIndex = selectedBandIndex,
                                                        spectrumBars = telemetry.spectrumBars,
                                                        showRta = showRta,
                                                        globalBypass = config.effects.globalBypass,
                                                        onSelectBand = viewModel::selectBand,
                                                        onDragBand = { bIdx, f, g ->
                                                            viewModel.updateEqBand(bIdx, freqHz = f, gainDb = g)
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    MasterMeterBar(
                                                        leftLevel = telemetry.masterLeftLevel,
                                                        rightLevel = telemetry.masterRightLevel,
                                                        gainReductionDb = telemetry.gainReductionDb
                                                    )
                                                }
                                                EqTuningScreen(
                                                    channel = activeChannel,
                                                    selectedBandIndex = selectedBandIndex,
                                                    soloAudition = soloAudition,
                                                    onSelectBand = viewModel::selectBand,
                                                    onUpdateBand = viewModel::updateEqBand,
                                                    onToggleEqMode = viewModel::toggleEqMode,
                                                    onToggleEqBypass = viewModel::toggleEqBypass,
                                                    onResetEq = viewModel::resetChannelEq,
                                                    onSetAllBandsEnabled = viewModel::setAllBandsEnabled,
                                                    onReorderBands = viewModel::reorderEqBandsByFrequency,
                                                    onToggleSoloAudition = viewModel::toggleSoloAudition,
                                                    modifier = Modifier.weight(0.53f).fillMaxHeight()
                                                )
                                            }
                                        }
                                        DspSection.CROSSOVER -> {
                                            Row(
                                                modifier = Modifier.fillMaxSize(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .weight(0.45f)
                                                        .fillMaxHeight(),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    FrequencyResponseGraph(
                                                        channel = activeChannel,
                                                        selectedBandIndex = selectedBandIndex,
                                                        spectrumBars = telemetry.spectrumBars,
                                                        showRta = showRta,
                                                        globalBypass = config.effects.globalBypass,
                                                        onSelectBand = viewModel::selectBand,
                                                        onDragBand = { bIdx, f, g ->
                                                            viewModel.updateEqBand(bIdx, freqHz = f, gainDb = g)
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    MasterMeterBar(
                                                        leftLevel = telemetry.masterLeftLevel,
                                                        rightLevel = telemetry.masterRightLevel,
                                                        gainReductionDb = telemetry.gainReductionDb
                                                    )
                                                }
                                                CrossoverScreen(
                                                    activeChannel = activeChannel,
                                                    allChannels = config.channels,
                                                    onSelectChannel = viewModel::selectChannel,
                                                    onUpdateCrossover = viewModel::updateCrossover,
                                                    modifier = Modifier.weight(0.55f).fillMaxHeight()
                                                )
                                            }
                                        }
                                        else -> {
                                            SectionBody(
                                                activeSection = activeSection,
                                                viewModel = viewModel,
                                                config = config,
                                                activeChannel = activeChannel,
                                                selectedChannelId = selectedChannelId,
                                                selectedBandIndex = selectedBandIndex,
                                                soloAudition = soloAudition,
                                                telemetry = telemetry,
                                                btState = btState,
                                                presets = presets,
                                                themeId = themeId,
                                                showRta = showRta,
                                                spectrumSource = spectrumSource,
                                                rtaGainDb = rtaGainDb,
                                                rtaSmoothing = rtaSmoothing,
                                                rtaDspWeighted = rtaDspWeighted,
                                                onRequestAudioPermission = {
                                                    audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            )
                                        }
                                    }
                                }

                                MasterRightRail(
                                    masterVolumeDb = config.effects.masterVolumeDb,
                                    masterMuted = config.effects.masterMuted,
                                    onVolumeChange = { db -> viewModel.updateMasterEffects { it.copy(masterVolumeDb = db) } },
                                    onToggleMute = { viewModel.updateMasterEffects { it.copy(masterMuted = !it.masterMuted) } }
                                )
                            }
                        }
                    }
                } else {
                    // --- PORTRAIT SMARTPHONE CLEAN 2.1 LAYOUT ---
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CleanStudioTopBar(
                            presetName = config.presetName,
                            globalBypass = config.effects.globalBypass,
                            spectrumSource = spectrumSource,
                            hasAudioPermission = telemetry.hasAudioPermission,
                            isRtaActive = telemetry.isRtaActive,
                            jileConnected = btState.connectionState == BtConnectionState.CONNECTED,
                            a2dpConnectedName = btState.activeAudioBtDeviceName,
                            isOnSettings = activeSection == DspSection.SETTINGS,
                            onToggleSpectrumSource = {
                                if (!telemetry.hasAudioPermission) {
                                    audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    val next = if (spectrumSource == SpectrumSource.DEVICE_MUSIC) {
                                        SpectrumSource.MICROPHONE
                                    } else {
                                        SpectrumSource.DEVICE_MUSIC
                                    }
                                    viewModel.setSpectrumSource(next)
                                }
                            },
                            onOpenPresets = { viewModel.selectSection(DspSection.PRESETS) },
                            onOpenBluetooth = { viewModel.selectSection(DspSection.BLUETOOTH) },
                            onOpenSettings = {
                                viewModel.selectSection(
                                    if (activeSection == DspSection.SETTINGS) DspSection.EQ else DspSection.SETTINGS
                                )
                            }
                        )

                        if (isTuningSection) {
                            ChannelSelectorBar(
                                channels = config.channels,
                                selectedChannelId = selectedChannelId,
                                linkLR = config.linkLR,
                                channelLevels = telemetry.channelLevels,
                                onSelectChannel = viewModel::selectChannel,
                                onToggleLinkLR = viewModel::toggleLinkLR
                            )
                        }

                        if (activeSection == DspSection.EQ || activeSection == DspSection.CROSSOVER) {
                            AnimatedVisibility(visible = graphExpandedInPortrait) {
                                FrequencyResponseGraph(
                                    channel = activeChannel,
                                    selectedBandIndex = selectedBandIndex,
                                    spectrumBars = telemetry.spectrumBars,
                                    showRta = showRta,
                                    globalBypass = config.effects.globalBypass,
                                    onSelectBand = viewModel::selectBand,
                                    onDragBand = { bIdx, f, g ->
                                        viewModel.updateEqBand(bIdx, freqHz = f, gainDb = g)
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = activeSection.titleTh,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.primaryBright,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (graphExpandedInPortrait) "ซ่อนกราฟ ▲" else "แสดงกราฟ ▼",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.tertiary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { graphExpandedInPortrait = !graphExpandedInPortrait }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            SectionBody(
                                activeSection = activeSection,
                                viewModel = viewModel,
                                config = config,
                                activeChannel = activeChannel,
                                selectedChannelId = selectedChannelId,
                                selectedBandIndex = selectedBandIndex,
                                soloAudition = soloAudition,
                                telemetry = telemetry,
                                btState = btState,
                                presets = presets,
                                themeId = themeId,
                                showRta = showRta,
                                spectrumSource = spectrumSource,
                                rtaGainDb = rtaGainDb,
                                rtaSmoothing = rtaSmoothing,
                                rtaDspWeighted = rtaDspWeighted,
                                onRequestAudioPermission = {
                                    audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionBody(
    activeSection: DspSection,
    viewModel: DspViewModel,
    config: com.example.dsp.DspConfiguration,
    activeChannel: com.example.dsp.DspChannel,
    selectedChannelId: Int,
    selectedBandIndex: Int,
    soloAudition: Boolean,
    telemetry: com.example.dsp.AudioTelemetry,
    btState: com.example.bluetooth.BluetoothUiState,
    presets: List<com.example.data.PresetEntity>,
    themeId: com.example.ui.theme.DspThemeId,
    showRta: Boolean,
    spectrumSource: SpectrumSource,
    rtaGainDb: Float,
    rtaSmoothing: com.example.dsp.RtaSmoothing,
    rtaDspWeighted: Boolean,
    onRequestAudioPermission: () -> Unit
) {
    when (activeSection) {
        DspSection.EQ -> EqTuningScreen(
            channel = activeChannel,
            selectedBandIndex = selectedBandIndex,
            soloAudition = soloAudition,
            onSelectBand = viewModel::selectBand,
            onUpdateBand = viewModel::updateEqBand,
            onToggleEqMode = viewModel::toggleEqMode,
            onToggleEqBypass = viewModel::toggleEqBypass,
            onResetEq = viewModel::resetChannelEq,
            onSetAllBandsEnabled = viewModel::setAllBandsEnabled,
            onReorderBands = viewModel::reorderEqBandsByFrequency,
            onToggleSoloAudition = viewModel::toggleSoloAudition
        )
        DspSection.CROSSOVER -> CrossoverScreen(
            activeChannel = activeChannel,
            allChannels = config.channels,
            onSelectChannel = viewModel::selectChannel,
            onUpdateCrossover = viewModel::updateCrossover
        )
        DspSection.DELAY -> DelayPolarityScreen(
            channels = config.channels,
            selectedChannelId = selectedChannelId,
            delayUnit = config.delayUnit,
            onSelectChannel = viewModel::selectChannel,
            onSelectDelayUnit = viewModel::setDelayUnit,
            onUpdateDelay = viewModel::updateChannelDelay,
            onAutoCalculateAlignment = viewModel::autoCalculateTimeAlignmentFromDistances
        )
        DspSection.MIXER_FX -> MixerEffectsScreen(
            channels = config.channels,
            selectedChannelId = selectedChannelId,
            effects = config.effects,
            telemetry = telemetry,
            onSelectChannel = viewModel::selectChannel,
            onUpdateChannelOutput = viewModel::updateChannelOutput,
            onTogglePhase = { chId, inv -> viewModel.updateChannelDelay(chId, phaseInverted = inv) },
            onUpdateEffects = viewModel::updateMasterEffects
        )
        DspSection.SETTINGS -> SettingsScreen(
            currentTheme = themeId,
            effects = config.effects,
            delayUnit = config.delayUnit,
            showRta = showRta,
            spectrumSource = spectrumSource,
            rtaGainDb = rtaGainDb,
            rtaSmoothing = rtaSmoothing,
            rtaDspWeighted = rtaDspWeighted,
            hasAudioPermission = telemetry.hasAudioPermission,
            rtaStatusNote = telemetry.rtaStatusNote,
            soloAudition = soloAudition,
            presetName = config.presetName,
            presetCount = presets.size,
            btState = btState,
            onSelectTheme = viewModel::selectTheme,
            onSelectSource = viewModel::selectAudioSource,
            onToggleRta = viewModel::setShowRta,
            onSelectSpectrumSource = viewModel::setSpectrumSource,
            onUpdateRtaGainDb = viewModel::setRtaGainDb,
            onSelectRtaSmoothing = viewModel::setRtaSmoothing,
            onToggleRtaDspWeighted = viewModel::setRtaDspWeighted,
            onRequestAudioPermission = onRequestAudioPermission,
            onToggleGlobalBypass = { b -> viewModel.updateMasterEffects { it.copy(globalBypass = b) } },
            onToggleSoloAudition = viewModel::toggleSoloAudition,
            onSelectDelayUnit = viewModel::setDelayUnit,
            onUpdateMasterVolume = { v -> viewModel.updateMasterEffects { it.copy(masterVolumeDb = v) } },
            onToggleMasterMute = { viewModel.updateMasterEffects { it.copy(masterMuted = !it.masterMuted) } },
            onNavigateSection = viewModel::selectSection
        )
        DspSection.PRESETS -> PresetsAndShareScreen(
            currentPresetName = config.presetName,
            presets = presets,
            onSavePreset = viewModel::savePreset,
            onLoadPreset = viewModel::loadPreset,
            onTogglePin = viewModel::togglePinPreset,
            onDeletePreset = viewModel::deletePreset,
            onCopyShareCode = viewModel::copyShareCode,
            onShareCodeText = viewModel::sharePresetAsCodeText,
            onShareFile = viewModel::sharePresetAsFile,
            onImportText = viewModel::importPresetFromText,
            onImportFileUri = viewModel::importPresetFromUri
        )
        DspSection.BLUETOOTH -> BluetoothJileScreen(
            btState = btState,
            onPermissionsUpdated = viewModel::onBluetoothPermissionsResult,
            onRefreshStandardBt = viewModel::refreshStandardBtAudio,
            onStartScan = viewModel::startBtScan,
            onStopScan = viewModel::stopBtScan,
            onConnectDevice = viewModel::connectBtDevice,
            onStartLoopbackTest = viewModel::startBtLoopbackTest,
            onDisconnect = viewModel::disconnectBt,
            onToggleAutoSync = viewModel::setBtAutoSync,
            onFullSync = viewModel::syncAllToJileDsp,
            onSaveHardwareSlot = viewModel::saveToJileHardwareSlot,
            onRecallHardwareSlot = viewModel::recallFromJileHardwareSlot
        )
        DspSection.GUIDE -> GuideScreen(
            onNavigateSection = viewModel::selectSection
        )
    }
}

@Composable
private fun CleanStudioTopBar(
    presetName: String,
    globalBypass: Boolean,
    spectrumSource: SpectrumSource,
    hasAudioPermission: Boolean,
    isRtaActive: Boolean,
    jileConnected: Boolean,
    a2dpConnectedName: String?,
    isOnSettings: Boolean,
    onToggleSpectrumSource: () -> Unit,
    onOpenPresets: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalDspPalette.current
    val btActive = jileConnected || a2dpConnectedName != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Brand + Active Preset Chip
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "JILE 2.1",
                style = MaterialTheme.typography.titleSmall,
                color = palette.primaryBright,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.background)
                    .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenPresets)
                    .padding(horizontal = 7.dp, vertical = 4.dp)
                    .testTag("top_preset_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (globalBypass) {
                    Text("BYP", style = MaterialTheme.typography.labelSmall, color = palette.danger, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = presetName,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Right: Spectrum Mode Switcher (Device Music <-> Live Mic), BT indicator, Settings (NO Play button!)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val rtaIcon = if (!hasAudioPermission || spectrumSource == SpectrumSource.MICROPHONE) {
                Icons.Default.Mic
            } else {
                Icons.Default.MusicNote
            }
            val rtaLabel = when {
                !hasAudioPermission -> "อนุญาตสเปกตรัม"
                spectrumSource == SpectrumSource.DEVICE_MUSIC -> "เพลงในเครื่อง"
                else -> "ไมค์มือถือ"
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (isRtaActive) palette.secondary.copy(alpha = 0.2f) else palette.panel)
                    .border(
                        width = 1.dp,
                        color = if (!hasAudioPermission) palette.warning else if (isRtaActive) palette.secondary else palette.border,
                        shape = RoundedCornerShape(7.dp)
                    )
                    .clickable(onClick = onToggleSpectrumSource)
                    .padding(horizontal = 7.dp, vertical = 5.dp)
                    .testTag("spectrum_source_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(
                        imageVector = rtaIcon,
                        contentDescription = "แหล่งสเปกตรัม",
                        tint = if (!hasAudioPermission) palette.warning else palette.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = rtaLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!hasAudioPermission) palette.warning else palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (btActive) palette.secondary.copy(alpha = 0.2f) else palette.panel)
                    .border(1.dp, if (btActive) palette.secondary else palette.border, RoundedCornerShape(7.dp))
                    .clickable(onClick = onOpenBluetooth)
                    .padding(horizontal = 7.dp, vertical = 5.dp)
                    .testTag("top_bt_pill")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(
                        imageVector = if (btActive) Icons.Default.BluetoothConnected else Icons.Default.Bluetooth,
                        contentDescription = "Bluetooth",
                        tint = if (btActive) palette.secondary else palette.tertiary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = when {
                            jileConnected -> "JILE"
                            a2dpConnectedName != null -> "A2DP"
                            else -> "BT"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (btActive) palette.secondary else palette.tertiary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (isOnSettings) palette.primary else palette.panel)
                    .border(1.dp, if (isOnSettings) palette.primary else palette.border, RoundedCornerShape(7.dp))
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 7.dp, vertical = 5.dp)
                    .testTag("top_settings_btn"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "ตั้งค่า",
                        tint = if (isOnSettings) palette.background else palette.primaryBright,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "ตั้งค่า",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOnSettings) palette.background else palette.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun MasterRightRail(
    masterVolumeDb: Float,
    masterMuted: Boolean,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit
) {
    val palette = LocalDspPalette.current
    Column(
        modifier = Modifier
            .width(56.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.panel)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text("MASTER", style = MaterialTheme.typography.labelSmall, color = palette.primaryBright, fontWeight = FontWeight.Bold)
        Text(
            text = "${masterVolumeDb.roundToInt()}dB",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textPrimary
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            VerticalFader(
                value = masterVolumeDb,
                valueRange = -48f..6f,
                onValueChange = onVolumeChange,
                defaultValue = -3f,
                isCenterZero = false,
                activeColor = palette.primary,
                enabled = !masterMuted,
                width = 40.dp,
                height = 160.dp
            )
        }
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .background(if (masterMuted) palette.danger else palette.background)
                .border(1.dp, if (masterMuted) palette.danger else palette.border, RoundedCornerShape(8.dp))
                .clickable(onClick = onToggleMute)
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (masterMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = "Master Mute",
                tint = if (masterMuted) palette.textPrimary else palette.secondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun PortraitBottomBar(
    activeSection: DspSection,
    onSelectSection: (DspSection) -> Unit
) {
    val palette = LocalDspPalette.current
    val navItems = listOf(
        DspSection.EQ to Icons.Default.GraphicEq,
        DspSection.CROSSOVER to Icons.Default.Tune,
        DspSection.DELAY to Icons.Default.Timer,
        DspSection.MIXER_FX to Icons.Default.Equalizer,
        DspSection.SETTINGS to Icons.Default.Settings
    )

    NavigationBar(
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
        windowInsets = WindowInsets.navigationBars
    ) {
        navItems.forEach { (section, icon) ->
            val selected = activeSection == section ||
                (section == DspSection.SETTINGS && activeSection in setOf(DspSection.PRESETS, DspSection.BLUETOOTH, DspSection.GUIDE))
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectSection(section) },
                icon = { Icon(icon, contentDescription = section.shortLabel) },
                label = { Text(section.shortLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = palette.background,
                    selectedTextColor = palette.primaryBright,
                    indicatorColor = palette.primary,
                    unselectedIconColor = palette.textSecondary,
                    unselectedTextColor = palette.textSecondary
                ),
                modifier = Modifier.testTag("nav_${section.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun LandscapeNavRail(
    activeSection: DspSection,
    isBtConnected: Boolean,
    onSelectSection: (DspSection) -> Unit
) {
    val palette = LocalDspPalette.current
    val railItems = listOf(
        DspSection.EQ to Icons.Default.GraphicEq,
        DspSection.CROSSOVER to Icons.Default.Tune,
        DspSection.DELAY to Icons.Default.Timer,
        DspSection.MIXER_FX to Icons.Default.Equalizer,
        DspSection.SETTINGS to Icons.Default.Settings,
        DspSection.PRESETS to Icons.Default.Bookmarks,
        DspSection.BLUETOOTH to (if (isBtConnected) Icons.Default.BluetoothConnected else Icons.Default.Bluetooth),
        DspSection.GUIDE to Icons.AutoMirrored.Filled.HelpOutline
    )

    NavigationRail(
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
        modifier = Modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets(0, 0, 0, 0))
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(4.dp))
            railItems.forEach { (section, icon) ->
                val selected = activeSection == section
                NavigationRailItem(
                    selected = selected,
                    onClick = { onSelectSection(section) },
                    icon = { Icon(icon, contentDescription = section.shortLabel, modifier = Modifier.size(20.dp)) },
                    label = { Text(section.shortLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = palette.background,
                        selectedTextColor = palette.primaryBright,
                        indicatorColor = palette.primary,
                        unselectedIconColor = palette.textSecondary,
                        unselectedTextColor = palette.textSecondary
                    ),
                    modifier = Modifier.testTag("rail_${section.name.lowercase()}")
                )
            }
        }
    }
}
