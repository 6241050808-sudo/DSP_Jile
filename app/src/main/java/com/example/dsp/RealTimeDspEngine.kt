package com.example.dsp

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Real-Time 32-Band Audio Spectrum & 2.1 Level Analyzer.
 * Supports two live smartphone capture modes (no Play button needed):
 * 1. DEVICE_MUSIC: Captures FFT directly from music currently playing on the device via Visualizer(0).
 * 2. MICROPHONE: Captures PCM directly from the mobile microphone via AudioRecord for acoustic RTA tuning.
 *
 * Includes adjustable RTA Gain (-12..+24 dB), Smoothing (Fast/Medium/Slow), and optional DSP Curve weighting.
 */
class RealTimeDspEngine(private val context: Context) {

    companion object {
        const val SAMPLE_RATE = 44100
        private const val MIC_BUFFER_FRAMES = 1024
        private const val BAND_COUNT = 32
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var captureJob: Job? = null

    @Volatile
    private var currentConfig: DspConfiguration = DspConfiguration()

    @Volatile
    private var activeAuditionChannelId: Int = 0

    @Volatile
    private var auditionSingleChannel: Boolean = false

    @Volatile
    private var spectrumSource: SpectrumSource = SpectrumSource.DEVICE_MUSIC

    @Volatile
    private var rtaEnabled: Boolean = true

    @Volatile
    private var rtaGainDb: Float = 6f

    @Volatile
    private var rtaSmoothing: RtaSmoothing = RtaSmoothing.MEDIUM

    @Volatile
    private var rtaDspWeighted: Boolean = true

    @Volatile
    private var activeChannelResponseDb: FloatArray = FloatArray(BAND_COUNT)

    @Volatile
    private var leftResponseLinear: FloatArray = FloatArray(BAND_COUNT) { 1f }

    @Volatile
    private var rightResponseLinear: FloatArray = FloatArray(BAND_COUNT) { 1f }

    @Volatile
    private var subResponseLinear: FloatArray = FloatArray(BAND_COUNT) { 1f }

    private val smoothedBars = FloatArray(BAND_COUNT)

    private val rtaFrequencies = DoubleArray(BAND_COUNT) { i ->
        25.0 * (16000.0 / 25.0).pow(i / (BAND_COUNT - 1).toDouble())
    }
    private val rtaCosCoeffs = DoubleArray(BAND_COUNT) { i ->
        2.0 * cos(2.0 * PI * rtaFrequencies[i] / SAMPLE_RATE)
    }
    private val hannWindow = DoubleArray(MIC_BUFFER_FRAMES) { n ->
        0.5 * (1.0 - cos(2.0 * PI * n / (MIC_BUFFER_FRAMES - 1)))
    }

    private val _telemetry = MutableStateFlow(
        AudioTelemetry(hasAudioPermission = hasRecordAudioPermission())
    )
    val telemetry: StateFlow<AudioTelemetry> = _telemetry.asStateFlow()

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun updateConfiguration(
        config: DspConfiguration,
        selectedChannelId: Int,
        soloSelectedChannel: Boolean
    ) {
        currentConfig = config
        activeAuditionChannelId = selectedChannelId
        auditionSingleChannel = soloSelectedChannel

        val chL = config.channels.getOrElse(0) { config.channels.first() }
        val chR = config.channels.getOrElse(1) { chL }
        val chSub = config.channels.getOrElse(2) { chL }
        val activeCh = config.channels.getOrElse(selectedChannelId) { chL }

        val secL = BiquadMath.buildChannelSections(chL, SAMPLE_RATE.toDouble())
        val secR = BiquadMath.buildChannelSections(chR, SAMPLE_RATE.toDouble())
        val secSub = BiquadMath.buildChannelSections(chSub, SAMPLE_RATE.toDouble())
        val secActive = if (config.effects.globalBypass) emptyList()
        else BiquadMath.buildChannelSections(activeCh, SAMPLE_RATE.toDouble())

        val newActiveDb = FloatArray(BAND_COUNT)
        val newL = FloatArray(BAND_COUNT)
        val newR = FloatArray(BAND_COUNT)
        val newSub = FloatArray(BAND_COUNT)

        for (i in 0 until BAND_COUNT) {
            val f = rtaFrequencies[i]
            newActiveDb[i] = BiquadMath.evaluateMagnitudeDb(secActive, SAMPLE_RATE.toDouble(), f)
            newL[i] = dbToLinear(BiquadMath.evaluateMagnitudeDb(secL, SAMPLE_RATE.toDouble(), f).toDouble()).toFloat()
            newR[i] = dbToLinear(BiquadMath.evaluateMagnitudeDb(secR, SAMPLE_RATE.toDouble(), f).toDouble()).toFloat()
            newSub[i] = dbToLinear(BiquadMath.evaluateMagnitudeDb(secSub, SAMPLE_RATE.toDouble(), f).toDouble()).toFloat()
        }

        activeChannelResponseDb = newActiveDb
        leftResponseLinear = newL
        rightResponseLinear = newR
        subResponseLinear = newSub
    }

    fun updateRtaSettings(
        enabled: Boolean = rtaEnabled,
        source: SpectrumSource = spectrumSource,
        gainDb: Float = rtaGainDb,
        smoothing: RtaSmoothing = rtaSmoothing,
        dspWeighted: Boolean = rtaDspWeighted
    ) {
        val sourceChanged = source != spectrumSource
        val enabledChanged = enabled != rtaEnabled
        rtaEnabled = enabled
        spectrumSource = source
        rtaGainDb = gainDb.coerceIn(-12f, 24f)
        rtaSmoothing = smoothing
        rtaDspWeighted = dspWeighted

        _telemetry.value = _telemetry.value.copy(
            spectrumSource = source,
            hasAudioPermission = hasRecordAudioPermission()
        )

        if (!rtaEnabled) {
            stop()
        } else if (sourceChanged || enabledChanged || captureJob?.isActive != true) {
            restartCapture()
        }
    }

    fun refreshPermissionAndStartIfEnabled() {
        val perm = hasRecordAudioPermission()
        _telemetry.value = _telemetry.value.copy(hasAudioPermission = perm)
        if (perm && rtaEnabled) {
            restartCapture()
        } else if (!perm) {
            stop()
            _telemetry.value = _telemetry.value.copy(
                rtaStatusNote = "กรุณาอนุญาตสิทธิ์ไมโครโฟนเพื่ออ่านสเปคตรัมเสียงในเครื่องหรือไมค์มือถือ"
            )
        }
    }

    fun start() {
        if (captureJob?.isActive == true) return
        if (!rtaEnabled) return
        restartCapture()
    }

    private fun restartCapture() {
        captureJob?.cancel()
        captureJob = null
        smoothedBars.fill(0f)

        val hasPerm = hasRecordAudioPermission()
        if (!hasPerm) {
            _telemetry.value = _telemetry.value.copy(
                isRtaActive = false,
                hasAudioPermission = false,
                spectrumBars = FloatArray(BAND_COUNT),
                rtaStatusNote = "ต้องอนุญาตสิทธิ์เสียง/ไมค์ เพื่ออ่านสเปคตรัมแบบเรียลไทม์"
            )
            return
        }

        captureJob = scope.launch {
            when (spectrumSource) {
                SpectrumSource.DEVICE_MUSIC -> runSystemVisualizerLoop()
                SpectrumSource.MICROPHONE -> runMicrophoneLoop()
            }
        }
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        smoothedBars.fill(0f)
        _telemetry.value = _telemetry.value.copy(
            isRtaActive = false,
            masterLeftLevel = 0f,
            masterRightLevel = 0f,
            channelLevels = FloatArray(3),
            spectrumBars = FloatArray(BAND_COUNT),
            gainReductionDb = 0f
        )
    }

    /**
     * Captures live FFT directly from any music playing on the smartphone (Android Visualizer session 0).
     */
    private suspend fun runSystemVisualizerLoop() {
        var visualizer: Visualizer? = null
        try {
            val vis = Visualizer(0)
            visualizer = vis
            val sizeRange = Visualizer.getCaptureSizeRange()
            val captureSize = sizeRange[1].coerceIn(256, 1024)
            vis.enabled = false
            vis.captureSize = captureSize
            runCatching { vis.scalingMode = Visualizer.SCALING_MODE_NORMALIZED }
            vis.enabled = true

            val fftBytes = ByteArray(captureSize)
            val sampleRateHz = (vis.samplingRate / 1000.0).takeIf { it in 8000.0..192000.0 } ?: SAMPLE_RATE.toDouble()
            val halfBins = captureSize / 2

            _telemetry.value = _telemetry.value.copy(
                isRtaActive = true,
                hasAudioPermission = true,
                spectrumSource = SpectrumSource.DEVICE_MUSIC,
                rtaStatusNote = "กำลังอ่านสเปคตรัมจากเพลงที่เล่นในเครื่อง"
            )

            while (currentCoroutineContext().isActive && rtaEnabled && spectrumSource == SpectrumSource.DEVICE_MUSIC) {
                val status = runCatching { vis.getFft(fftBytes) }.getOrDefault(Visualizer.ERROR)
                if (status == Visualizer.SUCCESS) {
                    val rawBands = FloatArray(BAND_COUNT)
                    val binHz = sampleRateHz / captureSize

                    for (b in 0 until BAND_COUNT) {
                        val centerHz = rtaFrequencies[b]
                        val prevHz = if (b == 0) centerHz * 0.85 else (rtaFrequencies[b - 1] + centerHz) * 0.5
                        val nextHz = if (b == BAND_COUNT - 1) centerHz * 1.15 else (centerHz + rtaFrequencies[b + 1]) * 0.5

                        val lowBin = (prevHz / binHz).toInt().coerceIn(1, halfBins - 1)
                        val highBin = (nextHz / binHz).roundToInt().coerceIn(lowBin, halfBins - 1)

                        var sumSq = 0.0
                        var count = 0
                        for (k in lowBin..highBin) {
                            val re = fftBytes[2 * k].toDouble()
                            val im = fftBytes[2 * k + 1].toDouble()
                            val mag = hypot(re, im) / 128.0
                            sumSq += mag * mag
                            count++
                        }
                        val rmsMag = if (count > 0) sqrt(sumSq / count) else 0.0
                        val dbVal = 20.0 * log10(rmsMag + 1e-4) + rtaGainDb
                        rawBands[b] = ((dbVal + 52.0) / 52.0).toFloat().coerceIn(0f, 1f)
                    }
                    publishSpectrumFrame(rawBands)
                }
                delay(35)
            }
        } catch (t: Throwable) {
            _telemetry.value = _telemetry.value.copy(
                isRtaActive = false,
                rtaStatusNote = "เครื่องนี้ไม่รองรับการอ่าน Audio Mix โดยตรง (${t.javaClass.simpleName}) กรุณาสลับเป็นไมค์มือถือ"
            )
        } finally {
            runCatching {
                visualizer?.enabled = false
                visualizer?.release()
            }
        }
    }

    /**
     * Captures live PCM audio directly from the smartphone microphone for acoustic RTA tuning.
     */
    @SuppressLint("MissingPermission")
    private suspend fun runMicrophoneLoop() {
        if (!hasRecordAudioPermission()) {
            _telemetry.value = _telemetry.value.copy(
                isRtaActive = false,
                hasAudioPermission = false,
                rtaStatusNote = "กรุณาอนุญาตสิทธิ์ไมโครโฟนเพื่ออ่านสเปคตรัมสด"
            )
            return
        }

        var recorder: AudioRecord? = null
        try {
            val minBytes = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(MIC_BUFFER_FRAMES * 2)

            val rec = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBytes
            )
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                rec.release()
                _telemetry.value = _telemetry.value.copy(
                    isRtaActive = false,
                    rtaStatusNote = "ไม่สามารถเปิดไมโครโฟนบนอุปกรณ์นี้ได้"
                )
                return
            }

            recorder = rec
            rec.startRecording()
            val pcmBuf = ShortArray(MIC_BUFFER_FRAMES)
            val windowed = DoubleArray(MIC_BUFFER_FRAMES)

            _telemetry.value = _telemetry.value.copy(
                isRtaActive = true,
                hasAudioPermission = true,
                spectrumSource = SpectrumSource.MICROPHONE,
                rtaStatusNote = "กำลังอ่านสเปคตรัมจากไมโครโฟนมือถือโดยตรง"
            )

            while (currentCoroutineContext().isActive && rtaEnabled && spectrumSource == SpectrumSource.MICROPHONE) {
                val read = rec.read(pcmBuf, 0, MIC_BUFFER_FRAMES)
                if (read > 0) {
                    val frames = read.coerceAtMost(MIC_BUFFER_FRAMES)
                    for (i in 0 until frames) {
                        windowed[i] = (pcmBuf[i] / 32768.0) * hannWindow[i]
                    }
                    for (i in frames until MIC_BUFFER_FRAMES) {
                        windowed[i] = 0.0
                    }

                    val rawBands = FloatArray(BAND_COUNT)
                    for (band in 0 until BAND_COUNT) {
                        val coeff = rtaCosCoeffs[band]
                        var s0: Double
                        var s1 = 0.0
                        var s2 = 0.0
                        for (n in 0 until MIC_BUFFER_FRAMES step 2) {
                            s0 = windowed[n] + coeff * s1 - s2
                            s2 = s1
                            s1 = s0
                        }
                        val power = (s1 * s1 + s2 * s2 - s1 * s2 * coeff).coerceAtLeast(0.0)
                        val mag = sqrt(power) / (MIC_BUFFER_FRAMES * 0.25)
                        val dbVal = 20.0 * log10(mag + 1e-4) + rtaGainDb
                        rawBands[band] = ((dbVal + 54.0) / 54.0).toFloat().coerceIn(0f, 1f)
                    }
                    publishSpectrumFrame(rawBands)
                } else {
                    delay(20)
                }
            }
        } catch (t: Throwable) {
            _telemetry.value = _telemetry.value.copy(
                isRtaActive = false,
                rtaStatusNote = "ไม่สามารถอ่านไมโครโฟนได้ (${t.localizedMessage ?: "AudioRecord error"})"
            )
        } finally {
            runCatching {
                recorder?.stop()
                recorder?.release()
            }
        }
    }

    private fun publishSpectrumFrame(rawBands: FloatArray) {
        val cfg = currentConfig
        val fx = cfg.effects
        val chL = cfg.channels.getOrElse(0) { cfg.channels.first() }
        val chR = cfg.channels.getOrElse(1) { chL }
        val chSub = cfg.channels.getOrElse(2) { chL }

        val alpha = rtaSmoothing.alpha
        val activeDb = activeChannelResponseDb
        val lResp = leftResponseLinear
        val rResp = rightResponseLinear
        val sResp = subResponseLinear
        val masterScale = if (fx.masterMuted) 0f else dbToLinear(fx.masterVolumeDb.toDouble()).toFloat().coerceAtMost(1.4f)

        var peakL = 0f
        var peakR = 0f
        var peakSub = 0f

        for (b in 0 until BAND_COUNT) {
            val baseVal = rawBands[b]
            val dspAdj = if (rtaDspWeighted && !fx.globalBypass) {
                (baseVal + (activeDb[b] / 54f)).coerceIn(0f, 1f)
            } else {
                baseVal
            }
            val smoothed = smoothedBars[b] * alpha + dspAdj * (1f - alpha)
            smoothedBars[b] = smoothed

            val lVal = if (chL.muted || fx.masterMuted) 0f
            else (baseVal * lResp[b] * dbToLinear(chL.levelDb.toDouble()).toFloat() * masterScale).coerceIn(0f, 1f)
            val rVal = if (chR.muted || fx.masterMuted) 0f
            else (baseVal * rResp[b] * dbToLinear(chR.levelDb.toDouble()).toFloat() * masterScale).coerceIn(0f, 1f)
            val subVal = if (chSub.muted || fx.masterMuted) 0f
            else (baseVal * sResp[b] * dbToLinear(chSub.levelDb.toDouble()).toFloat() * masterScale).coerceIn(0f, 1f)

            if (lVal > peakL) peakL = lVal
            if (rVal > peakR) peakR = rVal
            if (b <= 10 && subVal > peakSub) peakSub = subVal
        }

        val maxPeak = maxOf(peakL, peakR)
        val thresholdLin = dbToLinear(fx.compThresholdDb.toDouble()).toFloat()
        val gainRedDb = if (fx.compressorEnabled && !fx.globalBypass && maxPeak > thresholdLin && maxPeak > 1e-4f) {
            val overDb = 20.0 * log10(maxPeak / thresholdLin)
            (overDb * (1.0 - 1.0 / fx.compRatio.coerceAtLeast(1.0f))).toFloat().coerceAtLeast(0f)
        } else 0f

        _telemetry.value = _telemetry.value.copy(
            spectrumBars = smoothedBars.copyOf(),
            masterLeftLevel = peakL,
            masterRightLevel = peakR,
            channelLevels = floatArrayOf(peakL, peakR, peakSub),
            gainReductionDb = gainRedDb,
            spectrumSource = spectrumSource,
            isRtaActive = true
        )
    }

    private fun dbToLinear(db: Double): Double = 10.0.pow(db / 20.0)
}
