package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bluetooth.BtConnectionState
import com.example.dsp.AudioSource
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
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsolePanel
import com.example.ui.theme.ConsolePanelElevated
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.SignalRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun DspConsoleApp(
    viewModel: DspViewModel = viewModel()
) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val selectedChannelId by viewModel.selectedChannelId.collectAsStateWithLifecycle()
    val selectedBandIndex by viewModel.selectedBandIndex.collectAsStateWithLifecycle()
    val soloAudition by viewModel.soloAudition.collectAsStateWithLifecycle()
    val activeSection by viewModel.activeSection.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val btState by viewModel.bluetoothState.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var showRta by remember { mutableStateOf(true) }
    var graphExpandedInPortrait by remember { mutableStateOf(true) }
    val snackbarHostState = remember { SnackbarHostState() }

    val audioFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.loadLocalAudioFile(uri)
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    BackHandler(enabled = activeSection != DspSection.EQ) {
        viewModel.selectSection(DspSection.EQ)
    }

    val activeChannel = config.channels.getOrElse(selectedChannelId) { config.channels.first() }
    val pinnedPresets = remember(presets) { presets.filter { it.isPinned }.take(4) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val isLandscapeOrWide = maxWidth > maxHeight && maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianVoid,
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
                // --- LANDSCAPE / TABLET PRO WORKSTATION LAYOUT ---
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    LandscapeNavRail(
                        activeSection = activeSection,
                        isBtConnected = btState.connectionState == BtConnectionState.CONNECTED,
                        onSelectSection = viewModel::selectSection
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StudioTopBar(
                            presetName = config.presetName,
                            pinnedPresets = pinnedPresets,
                            isPlaying = telemetry.isPlaying,
                            inputSource = config.effects.inputSource,
                            loadedFileName = telemetry.loadedFileName,
                            showRta = showRta,
                            globalBypass = config.effects.globalBypass,
                            btState = btState.connectionState,
                            isCompact = false,
                            onLoadPreset = viewModel::loadPreset,
                            onTogglePlay = viewModel::toggleAudioPlayback,
                            onSelectSource = viewModel::selectAudioSource,
                            onPickAudioFile = { audioFileLauncher.launch(arrayOf("audio/*")) },
                            onToggleRta = { showRta = !showRta },
                            onToggleGlobalBypass = {
                                viewModel.updateMasterEffects { it.copy(globalBypass = !it.globalBypass) }
                            },
                            onOpenBluetooth = { viewModel.selectSection(DspSection.BLUETOOTH) },
                            onOpenGuide = { viewModel.selectSection(DspSection.GUIDE) }
                        )

                        if (activeSection in setOf(DspSection.EQ, DspSection.CROSSOVER, DspSection.DELAY, DspSection.MIXER_FX)) {
                            ChannelSelectorBar(
                                channels = config.channels,
                                selectedChannelId = selectedChannelId,
                                linkedPairs = config.linkedPairs,
                                activeGroup = config.activeGroup,
                                channelLevels = telemetry.channelLevels,
                                onSelectChannel = viewModel::selectChannel,
                                onTogglePairLink = viewModel::togglePairLink,
                                onSelectGroup = viewModel::setGroupMode
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Main Content Area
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
                                            showRta = showRta,
                                            graphExpanded = true
                                        )
                                    }
                                }
                            }

                            // Docked Right Master Volume Fader Strip (matches JL Audio TüN right bar)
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
                // --- PORTRAIT SMARTPHONE LAYOUT ---
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioTopBar(
                        presetName = config.presetName,
                        pinnedPresets = pinnedPresets,
                        isPlaying = telemetry.isPlaying,
                        inputSource = config.effects.inputSource,
                        loadedFileName = telemetry.loadedFileName,
                        showRta = showRta,
                        globalBypass = config.effects.globalBypass,
                        btState = btState.connectionState,
                        isCompact = true,
                        onLoadPreset = viewModel::loadPreset,
                        onTogglePlay = viewModel::toggleAudioPlayback,
                        onSelectSource = viewModel::selectAudioSource,
                        onPickAudioFile = { audioFileLauncher.launch(arrayOf("audio/*")) },
                        onToggleRta = { showRta = !showRta },
                        onToggleGlobalBypass = {
                            viewModel.updateMasterEffects { it.copy(globalBypass = !it.globalBypass) }
                        },
                        onOpenBluetooth = { viewModel.selectSection(DspSection.BLUETOOTH) },
                        onOpenGuide = { viewModel.selectSection(DspSection.GUIDE) }
                    )

                    if (activeSection in setOf(DspSection.EQ, DspSection.CROSSOVER, DspSection.DELAY, DspSection.MIXER_FX)) {
                        ChannelSelectorBar(
                            channels = config.channels,
                            selectedChannelId = selectedChannelId,
                            linkedPairs = config.linkedPairs,
                            activeGroup = config.activeGroup,
                            channelLevels = telemetry.channelLevels,
                            onSelectChannel = viewModel::selectChannel,
                            onTogglePairLink = viewModel::togglePairLink,
                            onSelectGroup = viewModel::setGroupMode
                        )
                    }

                    // Master Volume + Live VU Meters compact strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MasterMeterBar(
                            leftLevel = telemetry.masterLeftLevel,
                            rightLevel = telemetry.masterRightLevel,
                            gainReductionDb = telemetry.gainReductionDb,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ConsolePanel)
                                .border(1.dp, ConsoleBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { viewModel.updateMasterEffects { it.copy(masterMuted = !it.masterMuted) } },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (config.effects.masterMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Master Mute",
                                    tint = if (config.effects.masterMuted) SignalRed else PhosphorGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Slider(
                                value = config.effects.masterVolumeDb,
                                onValueChange = { v -> viewModel.updateMasterEffects { it.copy(masterVolumeDb = v) } },
                                valueRange = -48f..6f,
                                colors = SliderDefaults.colors(thumbColor = AmberPrimary, activeTrackColor = AmberPrimary),
                                modifier = Modifier.width(84.dp)
                            )
                            Text(
                                text = "${config.effects.masterVolumeDb.roundToInt()}dB",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberBright,
                                modifier = Modifier.width(34.dp)
                            )
                        }
                    }

                    // Collapsible Graph Toggle in Portrait for EQ & Crossover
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
                                color = AmberBright
                            )
                            Text(
                                text = if (graphExpandedInPortrait) "ซ่อนกราฟ ▲" else "แสดงกราฟ ▼",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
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
                            showRta = showRta,
                            graphExpanded = false
                        )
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
    showRta: Boolean,
    graphExpanded: Boolean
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
private fun StudioTopBar(
    presetName: String,
    pinnedPresets: List<com.example.data.PresetEntity>,
    isPlaying: Boolean,
    inputSource: AudioSource,
    loadedFileName: String?,
    showRta: Boolean,
    globalBypass: Boolean,
    btState: BtConnectionState,
    isCompact: Boolean,
    onLoadPreset: (com.example.data.PresetEntity) -> Unit,
    onTogglePlay: () -> Unit,
    onSelectSource: (AudioSource) -> Unit,
    onPickAudioFile: () -> Unit,
    onToggleRta: () -> Unit,
    onToggleGlobalBypass: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenGuide: () -> Unit
) {
    var showSourceMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ConsoleSurface)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Brand + Audio Play Transport
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "JILE DSP",
                    style = MaterialTheme.typography.titleSmall,
                    color = AmberBright,
                    fontWeight = FontWeight.Bold
                )

                // Play/Pause live DSP Audio
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isPlaying) PhosphorGreen else ConsolePanelElevated)
                        .border(1.dp, if (isPlaying) PhosphorGreen else ConsoleBorder, RoundedCornerShape(7.dp))
                        .clickable(onClick = onTogglePlay)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("audio_play_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause Audio" else "Play Audio",
                            tint = if (isPlaying) ObsidianVoid else PhosphorGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isPlaying) "LIVE" else "PLAY",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPlaying) ObsidianVoid else TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Source Selector Dropdown
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(ObsidianVoid)
                            .border(1.dp, ConsoleBorder, RoundedCornerShape(7.dp))
                            .clickable { showSourceMenu = true }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("source_selector"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (inputSource == AudioSource.AUDIO_FILE && loadedFileName != null) {
                                loadedFileName.take(12)
                            } else inputSource.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(expanded = showSourceMenu, onDismissRequest = { showSourceMenu = false }) {
                        AudioSource.entries.forEach { src ->
                            DropdownMenuItem(
                                text = { Text(src.label) },
                                onClick = {
                                    showSourceMenu = false
                                    if (src == AudioSource.AUDIO_FILE) onPickAudioFile()
                                    else onSelectSource(src)
                                }
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onPickAudioFile,
                    modifier = Modifier.size(34.dp).testTag("pick_audio_file_btn")
                ) {
                    Icon(Icons.Default.AudioFile, contentDescription = "Pick Audio File", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }

            // Right utility pills: RTA, BYPASS, JILE BT, GUIDE
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (showRta) PhosphorGreen.copy(alpha = 0.2f) else ConsolePanel)
                        .border(1.dp, if (showRta) PhosphorGreen else ConsoleBorder, RoundedCornerShape(6.dp))
                        .clickable(onClick = onToggleRta)
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                ) {
                    Text("RTA", style = MaterialTheme.typography.labelSmall, color = if (showRta) PhosphorGreen else TextMuted)
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (globalBypass) SignalRed.copy(alpha = 0.25f) else ConsolePanel)
                        .border(1.dp, if (globalBypass) SignalRed else ConsoleBorder, RoundedCornerShape(6.dp))
                        .clickable(onClick = onToggleGlobalBypass)
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                        .testTag("global_bypass_btn")
                ) {
                    Text("BYP", style = MaterialTheme.typography.labelSmall, color = if (globalBypass) SignalRed else TextMuted)
                }

                val isBtConn = btState == BtConnectionState.CONNECTED
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isBtConn) PhosphorGreen.copy(alpha = 0.22f) else ConsolePanel)
                        .border(1.dp, if (isBtConn) PhosphorGreen else ElectricCyan.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenBluetooth)
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                        .testTag("top_bt_pill")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(
                            imageVector = if (isBtConn) Icons.Default.BluetoothConnected else Icons.Default.Bluetooth,
                            contentDescription = "Jile Bluetooth",
                            tint = if (isBtConn) PhosphorGreen else ElectricCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        if (!isCompact) {
                            Text(
                                text = if (isBtConn) "JILE OK" else "BT",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isBtConn) PhosphorGreen else ElectricCyan
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(ConsolePanel)
                        .border(1.dp, ConsoleBorder, RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenGuide)
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                        .testTag("top_guide_pill")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = "คู่มือการใช้งาน",
                        tint = AmberBright,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        // Pinned Quick-Preset Setup Tabs (matches JL Audio TüN top preset tabs!)
        if (pinnedPresets.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SETUP:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                pinnedPresets.forEach { preset ->
                    val active = preset.name == presetName
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (active) AmberDim else ObsidianVoid)
                            .border(1.dp, if (active) AmberPrimary else ConsoleBorder, RoundedCornerShape(5.dp))
                            .clickable { onLoadPreset(preset) }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (active) PhosphorGreen else TextMuted)
                        )
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) AmberBright else TextSecondary,
                            maxLines = 1
                        )
                    }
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
    Column(
        modifier = Modifier
            .width(56.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(ConsolePanel)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text("MASTER", style = MaterialTheme.typography.labelSmall, color = AmberBright, fontWeight = FontWeight.Bold)
        Text(
            text = "${masterVolumeDb.roundToInt()}dB",
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            VerticalFader(
                value = masterVolumeDb,
                valueRange = -48f..6f,
                onValueChange = onVolumeChange,
                defaultValue = -3f,
                isCenterZero = false,
                activeColor = AmberPrimary,
                enabled = !masterMuted,
                width = 40.dp,
                height = 160.dp
            )
        }
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .background(if (masterMuted) SignalRed else ObsidianVoid)
                .border(1.dp, if (masterMuted) SignalRed else ConsoleBorder, RoundedCornerShape(8.dp))
                .clickable(onClick = onToggleMute)
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (masterMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = "Master Mute",
                tint = if (masterMuted) TextPrimary else PhosphorGreen,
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
    val navItems = listOf(
        DspSection.EQ to Icons.Default.GraphicEq,
        DspSection.CROSSOVER to Icons.Default.Tune,
        DspSection.DELAY to Icons.Default.Timer,
        DspSection.MIXER_FX to Icons.Default.Equalizer,
        DspSection.PRESETS to Icons.Default.Bookmarks
    )

    NavigationBar(
        containerColor = ConsoleSurface,
        contentColor = TextPrimary,
        windowInsets = WindowInsets.navigationBars
    ) {
        navItems.forEach { (section, icon) ->
            val selected = activeSection == section
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectSection(section) },
                icon = { Icon(icon, contentDescription = section.shortLabel) },
                label = { Text(section.shortLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ObsidianVoid,
                    selectedTextColor = AmberBright,
                    indicatorColor = AmberPrimary,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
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
    val railItems = listOf(
        DspSection.EQ to Icons.Default.GraphicEq,
        DspSection.CROSSOVER to Icons.Default.Tune,
        DspSection.DELAY to Icons.Default.Timer,
        DspSection.MIXER_FX to Icons.Default.Equalizer,
        DspSection.PRESETS to Icons.Default.Bookmarks,
        DspSection.BLUETOOTH to (if (isBtConnected) Icons.Default.BluetoothConnected else Icons.Default.Bluetooth),
        DspSection.GUIDE to Icons.AutoMirrored.Filled.HelpOutline
    )

    NavigationRail(
        containerColor = ConsoleSurface,
        contentColor = TextPrimary,
        modifier = Modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets(0, 0, 0, 0))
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
                    selectedIconColor = ObsidianVoid,
                    selectedTextColor = AmberBright,
                    indicatorColor = AmberPrimary,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                ),
                modifier = Modifier.testTag("rail_${section.name.lowercase()}")
            )
        }
    }
}
