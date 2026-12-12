package com.example.dsp

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Real-time 44.1kHz Stereo PCM Audio DSP Engine.
 * Processes live test signals, built-in studio groove, or decoded local audio files
 * through real-time HPF/LPF crossovers, 10-band PEQ, time alignment delay, phase invert,
 * Mid/Side stereo widener, Schroeder reverb, dynamic bass, and RMS/Peak compressor.
 */
class RealTimeDspEngine(private val context: Context) {

    companion object {
        const val SAMPLE_RATE = 44100
        private const val BUFFER_FRAMES = 1024
        private const val MAX_DELAY_SAMPLES = 2205 // 50ms at 44.1kHz
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null

    @Volatile
    private var currentConfig: DspConfiguration = DspConfiguration()

    @Volatile
    private var activeAuditionChannelId: Int = 0

    @Volatile
    private var auditionSingleChannel: Boolean = false

    @Volatile
    private var decodedFilePcm: ShortArray? = null

    @Volatile
    private var decodedFileSampleRate: Int = SAMPLE_RATE

    @Volatile
    private var decodedFileChannels: Int = 2

    @Volatile
    private var fileCursor: Int = 0

    private val _telemetry = MutableStateFlow(AudioTelemetry())
    val telemetry: StateFlow<AudioTelemetry> = _telemetry.asStateFlow()

    // Cached coefficients rebuilt atomically on parameter updates
    @Volatile
    private var leftSections: List<BiquadCoefficients> = emptyList()
    @Volatile
    private var rightSections: List<BiquadCoefficients> = emptyList()
    @Volatile
    private var dynamicBassCoeff: BiquadCoefficients = BiquadCoefficients.UNITY

    // Filter state arrays (max 24 sections per channel)
    private val leftBiquads = Array(24) { BiquadState() }
    private val rightBiquads = Array(24) { BiquadState() }
    private val dynBassLeft = BiquadState()
    private val dynBassRight = BiquadState()

    // Delay ring buffers
    private val delayBufL = DoubleArray(MAX_DELAY_SAMPLES)
    private val delayBufR = DoubleArray(MAX_DELAY_SAMPLES)
    private var delayWriteIdx = 0

    // Schroeder Reverb Comb + Allpass buffers
    private val combDelays = intArrayOf(1116, 1188, 1277, 1356)
    private val combBuffersL = Array(4) { DoubleArray(combDelays[it]) }
    private val combBuffersR = Array(4) { DoubleArray(combDelays[it] + 23) }
    private val combIdxL = IntArray(4)
    private val combIdxR = IntArray(4)
    private val allpassDelays = intArrayOf(556, 441)
    private val apBuffersL = Array(2) { DoubleArray(allpassDelays[it]) }
    private val apBuffersR = Array(2) { DoubleArray(allpassDelays[it] + 17) }
    private val apIdxL = IntArray(2)
    private val apIdxR = IntArray(2)

    // Goertzel / RTA center frequencies (32 bands from 25Hz to 16kHz)
    private val rtaFrequencies = DoubleArray(32) { i ->
        25.0 * (16000.0 / 25.0).pow(i / 31.0)
    }
    private val rtaCosCoeffs = DoubleArray(32) { i ->
        2.0 * cos(2.0 * PI * rtaFrequencies[i] / SAMPLE_RATE)
    }
    private val rtaWindow = DoubleArray(BUFFER_FRAMES)

    fun updateConfiguration(
        config: DspConfiguration,
        selectedChannelId: Int,
        soloSelectedChannel: Boolean
    ) {
        currentConfig = config
        activeAuditionChannelId = selectedChannelId
        auditionSingleChannel = soloSelectedChannel

        val (chL, chR) = resolveStereoPairChannels(config, selectedChannelId, soloSelectedChannel)
        leftSections = BiquadMath.buildChannelSections(chL, SAMPLE_RATE.toDouble())
        rightSections = BiquadMath.buildChannelSections(chR, SAMPLE_RATE.toDouble())
        dynamicBassCoeff = if (config.effects.dynamicBassDb > 0.05f || config.effects.loudnessContour) {
            val boost = config.effects.dynamicBassDb + if (config.effects.loudnessContour) 4.0f else 0f
            BiquadMath.designLowShelf(SAMPLE_RATE.toDouble(), 75.0, 0.707, boost.toDouble())
        } else {
            BiquadCoefficients.UNITY
        }
    }

    private fun resolveStereoPairChannels(
        config: DspConfiguration,
        selectedId: Int,
        soloSelected: Boolean
    ): Pair<DspChannel, DspChannel> {
        val selected = config.channels.getOrElse(selectedId) { config.channels.first() }
        if (soloSelected) return selected to selected
        val pairStart = selected.pairIndex * 2
        val chL = config.channels.getOrElse(pairStart) { selected }
        val chR = config.channels.getOrElse(pairStart + 1) { chL }
        return chL to chR
    }

    fun togglePlayback() {
        if (_telemetry.value.isPlaying) {
            stop()
        } else {
            start()
        }
    }

    fun start() {
        if (playbackJob?.isActive == true) return
        resetFilterStates()
        _telemetry.value = _telemetry.value.copy(isPlaying = true)
        playbackJob = scope.launch {
            runAudioLoop()
        }
    }

    fun stop() {
        playbackJob?.cancel()
        playbackJob = null
        _telemetry.value = _telemetry.value.copy(
            isPlaying = false,
            masterLeftLevel = 0f,
            masterRightLevel = 0f,
            channelLevels = FloatArray(8),
            spectrumBars = FloatArray(32),
            gainReductionDb = 0f
        )
    }

    fun loadAudioFile(uri: Uri): Result<String> = runCatching {
        val displayName = resolveDisplayName(uri) ?: "Custom Audio Track"
        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = f
                break
            }
        }
        require(trackIndex >= 0 && format != null) { "No audio track found in selected file" }
        extractor.selectTrack(trackIndex)

        val mime = format.getString(MediaFormat.KEY_MIME)!!
        val srcRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val srcChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val pcmSamples = ArrayList<Short>(srcRate * srcChannels * 30)
        val maxSamples = srcRate * srcChannels * 90 // Up to 90s smooth buffer in RAM
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false

        try {
            while (!outputDone && pcmSamples.size < maxSamples) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val readSize = extractor.readSampleData(inBuf, 0)
                        if (readSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, readSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 5000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        while (shortBuf.hasRemaining() && pcmSamples.size < maxSamples) {
                            pcmSamples.add(shortBuf.get())
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }
        } finally {
            codec.stop()
            codec.release()
            extractor.release()
        }

        val outArray = ShortArray(pcmSamples.size) { pcmSamples[it] }
        decodedFileSampleRate = srcRate
        decodedFileChannels = srcChannels.coerceAtLeast(1)
        decodedFilePcm = outArray
        fileCursor = 0
        _telemetry.value = _telemetry.value.copy(loadedFileName = displayName)
        if (!_telemetry.value.isPlaying) start()
        displayName
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        }.getOrNull()
    }

    private fun resetFilterStates() {
        leftBiquads.forEach { it.reset() }
        rightBiquads.forEach { it.reset() }
        dynBassLeft.reset()
        dynBassRight.reset()
        delayBufL.fill(0.0)
        delayBufR.fill(0.0)
    }

    private suspend fun runAudioLoop() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(BUFFER_FRAMES * 4)

        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(minBufBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        val pcmOut = ShortArray(BUFFER_FRAMES * 2)
        val byteOut = ByteArray(BUFFER_FRAMES * 4)
        var sampleCounter = 0L

        // Pink noise Paul Kellet state
        var b0 = 0.0; var b1 = 0.0; var b2 = 0.0
        var b3 = 0.0; var b4 = 0.0; var b5 = 0.0; var b6 = 0.0
        var sweepPhase = 0.0
        var compEnv = 0.0

        try {
            audioTrack.play()
            while (coroutineContextIsActive()) {
                val cfg = currentConfig
                val fx = cfg.effects
                val (chL, chR) = resolveStereoPairChannels(cfg, activeAuditionChannelId, auditionSingleChannel)
                val secL = leftSections
                val secR = rightSections
                val dynCoeff = dynamicBassCoeff

                val gainL = if (chL.muted) 0.0 else dbToLinear(chL.levelDb.toDouble())
                val gainR = if (chR.muted) 0.0 else dbToLinear(chR.levelDb.toDouble())
                val masterGain = if (fx.masterMuted) 0.0 else dbToLinear(fx.masterVolumeDb.toDouble())

                val delaySampL = ((chL.delay.totalDelayMs / 1000.0) * SAMPLE_RATE).toInt().coerceIn(0, MAX_DELAY_SAMPLES - 1)
                val delaySampR = ((chR.delay.totalDelayMs / 1000.0) * SAMPLE_RATE).toInt().coerceIn(0, MAX_DELAY_SAMPLES - 1)
                val phaseL = if (chL.delay.phaseInverted) -1.0 else 1.0
                val phaseR = if (chR.delay.phaseInverted) -1.0 else 1.0

                val attackCoeff = exp(-1.0 / ((fx.attackMs.coerceAtLeast(1) / 1000.0) * SAMPLE_RATE))
                val releaseCoeff = exp(-1.0 / ((fx.releaseMs.coerceAtLeast(10) / 1000.0) * SAMPLE_RATE))
                val thresholdLin = dbToLinear(fx.compThresholdDb.toDouble())

                var peakL = 0.0
                var peakR = 0.0
                var maxGainRedDb = 0.0

                for (i in 0 until BUFFER_FRAMES) {
                    val t = sampleCounter.toDouble() / SAMPLE_RATE
                    var inL = 0.0
                    var inR = 0.0

                    when (fx.inputSource) {
                        AudioSource.PINK_NOISE -> {
                            val white = Random.nextDouble(-1.0, 1.0)
                            b0 = 0.99886 * b0 + white * 0.0555179
                            b1 = 0.99332 * b1 + white * 0.0750759
                            b2 = 0.96900 * b2 + white * 0.1538520
                            b3 = 0.86650 * b3 + white * 0.3104856
                            b4 = 0.55000 * b4 + white * 0.5329522
                            b5 = -0.7616 * b5 - white * 0.0168980
                            val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.06
                            b6 = white * 0.115926
                            inL = pink
                            inR = pink
                        }
                        AudioSource.SINE_SWEEP -> {
                            val sweepPos = (t % 8.0) / 8.0
                            val freq = 22.0 * (18000.0 / 22.0).pow(sweepPos)
                            sweepPhase += 2.0 * PI * freq / SAMPLE_RATE
                            if (sweepPhase > 2.0 * PI) sweepPhase -= 2.0 * PI
                            val s = sin(sweepPhase) * 0.32
                            inL = s
                            inR = s
                        }
                        AudioSource.SUB_PULSE -> {
                            val beatPos = t % 0.65
                            val env = exp(-beatPos * 7.5)
                            val f = 44.0 + 38.0 * exp(-beatPos * 28.0)
                            val s = sin(2.0 * PI * f * beatPos) * env * 0.65
                            inL = s
                            inR = s
                        }
                        AudioSource.AUDIO_FILE -> {
                            val filePcm = decodedFilePcm
                            if (filePcm != null && filePcm.isNotEmpty()) {
                                val step = if (decodedFileSampleRate != SAMPLE_RATE) {
                                    decodedFileSampleRate.toDouble() / SAMPLE_RATE
                                } else 1.0
                                val idx = (fileCursor * decodedFileChannels) % filePcm.size
                                inL = filePcm[idx] / 32768.0
                                inR = if (decodedFileChannels > 1 && idx + 1 < filePcm.size) {
                                    filePcm[idx + 1] / 32768.0
                                } else inL
                                if (step == 1.0 || (i and 1) == 0) {
                                    fileCursor = (fileCursor + 1) % (filePcm.size / decodedFileChannels).coerceAtLeast(1)
                                }
                            } else {
                                // Fallback to groove if no file selected yet
                                val (gL, gR) = synthesizeStudioGroove(t)
                                inL = gL; inR = gR
                            }
                        }
                        else -> {
                            // Built-in studio groove (also feeds preview when hardware source selected)
                            val (gL, gR) = synthesizeStudioGroove(t)
                            inL = gL; inR = gR
                        }
                    }

                    var outL = inL
                    var outR = inR

                    if (!fx.globalBypass) {
                        // 1. Dynamic Bass / Loudness shelf
                        if (dynCoeff !== BiquadCoefficients.UNITY) {
                            outL = dynBassLeft.process(outL, dynCoeff)
                            outR = dynBassRight.process(outR, dynCoeff)
                        }

                        // 2. Crossover (HPF/LPF) + 10-band Parametric EQ
                        val countL = secL.size.coerceAtMost(leftBiquads.size)
                        for (s in 0 until countL) {
                            outL = leftBiquads[s].process(outL, secL[s])
                        }
                        val countR = secR.size.coerceAtMost(rightBiquads.size)
                        for (s in 0 until countR) {
                            outR = rightBiquads[s].process(outR, secR[s])
                        }

                        // 3. Time Alignment Delay + Phase Inversion
                        delayBufL[delayWriteIdx] = outL
                        delayBufR[delayWriteIdx] = outR
                        val readL = (delayWriteIdx - delaySampL + MAX_DELAY_SAMPLES) % MAX_DELAY_SAMPLES
                        val readR = (delayWriteIdx - delaySampR + MAX_DELAY_SAMPLES) % MAX_DELAY_SAMPLES
                        outL = delayBufL[readL] * phaseL
                        outR = delayBufR[readR] * phaseR
                        delayWriteIdx = (delayWriteIdx + 1) % MAX_DELAY_SAMPLES

                        // 4. Mid / Side Stereo Widener
                        if (abs(fx.stereoWidth - 1.0f) > 0.02f) {
                            val mid = (outL + outR) * 0.5
                            val side = (outL - outR) * 0.5 * fx.stereoWidth
                            outL = mid + side
                            outR = mid - side
                        }

                        // 5. Schroeder Reverb
                        if (fx.reverbEnabled && fx.reverbMix > 0.01f) {
                            val feedback = 0.65 + fx.reverbRoomSize * 0.23
                            var revL = 0.0
                            var revR = 0.0
                            for (c in 0 until 4) {
                                val bufL = combBuffersL[c]
                                val idxL = combIdxL[c]
                                val delayedL = bufL[idxL]
                                bufL[idxL] = outL + delayedL * feedback
                                combIdxL[c] = (idxL + 1) % bufL.size
                                revL += delayedL

                                val bufR = combBuffersR[c]
                                val idxR = combIdxR[c]
                                val delayedR = bufR[idxR]
                                bufR[idxR] = outR + delayedR * feedback
                                combIdxR[c] = (idxR + 1) % bufR.size
                                revR += delayedR
                            }
                            revL *= 0.25
                            revR *= 0.25
                            for (a in 0 until 2) {
                                val apL = apBuffersL[a]
                                val iL = apIdxL[a]
                                val dL = apL[iL]
                                val vL = revL + dL * 0.5
                                apL[iL] = vL
                                apIdxL[a] = (iL + 1) % apL.size
                                revL = dL - vL * 0.5

                                val apR = apBuffersR[a]
                                val iR = apIdxR[a]
                                val dR = apR[iR]
                                val vR = revR + dR * 0.5
                                apR[iR] = vR
                                apIdxR[a] = (iR + 1) % apR.size
                                revR = dR - vR * 0.5
                            }
                            val mix = fx.reverbMix.toDouble().coerceIn(0.0, 0.8)
                            outL = outL * (1.0 - mix * 0.4) + revL * mix
                            outR = outR * (1.0 - mix * 0.4) + revR * mix
                        }

                        // 6. Channel Level Trim
                        outL *= gainL
                        outR *= gainR

                        // 7. Dynamic Compressor / Limiter
                        if (fx.compressorEnabled) {
                            val detector = maxOf(abs(outL), abs(outR))
                            compEnv = if (detector > compEnv) {
                                attackCoeff * compEnv + (1.0 - attackCoeff) * detector
                            } else {
                                releaseCoeff * compEnv + (1.0 - releaseCoeff) * detector
                            }
                            if (compEnv > thresholdLin && compEnv > 1e-6) {
                                val overDb = 20.0 * log10(compEnv / thresholdLin)
                                val reducedDb = overDb * (1.0 - 1.0 / fx.compRatio.coerceAtLeast(1.0f))
                                val compGain = dbToLinear(-reducedDb)
                                outL *= compGain
                                outR *= compGain
                                if (reducedDb > maxGainRedDb) maxGainRedDb = reducedDb
                            }
                        }
                    }

                    // 8. Master Gain + Soft Limiter
                    outL = tanh(outL * masterGain)
                    outR = tanh(outR * masterGain)

                    rtaWindow[i] = (outL + outR) * 0.5
                    if (abs(outL) > peakL) peakL = abs(outL)
                    if (abs(outR) > peakR) peakR = abs(outR)

                    val sL = (outL * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                    val sR = (outR * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                    pcmOut[i * 2] = sL
                    pcmOut[i * 2 + 1] = sR
                    sampleCounter++
                }

                // Write little-endian bytes to AudioTrack
                var bIdx = 0
                for (s in pcmOut) {
                    byteOut[bIdx++] = (s.toInt() and 0xFF).toByte()
                    byteOut[bIdx++] = ((s.toInt() ushr 8) and 0xFF).toByte()
                }
                audioTrack.write(byteOut, 0, byteOut.size)

                // Compute 32-band RTA spectrum via Goertzel algorithm
                val spectrum = FloatArray(32)
                for (band in 0 until 32) {
                    val coeff = rtaCosCoeffs[band]
                    var s0 = 0.0
                    var s1 = 0.0
                    var s2 = 0.0
                    for (n in 0 until BUFFER_FRAMES step 2) {
                        s0 = rtaWindow[n] + coeff * s1 - s2
                        s2 = s1
                        s1 = s0
                    }
                    val power = (s1 * s1 + s2 * s2 - s1 * s2 * coeff).coerceAtLeast(0.0)
                    val mag = sqrt(power) / (BUFFER_FRAMES * 0.25)
                    val dbNorm = ((20.0 * log10(mag + 1e-4) + 54.0) / 54.0).toFloat().coerceIn(0f, 1f)
                    spectrum[band] = dbNorm
                }

                // Compute per-channel output meter levels from channel trims + active output
                val avgLevel = ((peakL + peakR) * 0.5).toFloat().coerceIn(0f, 1f)
                val chLevels = FloatArray(8) { idx ->
                    val c = cfg.channels.getOrNull(idx)
                    if (c == null || c.muted || fx.masterMuted) 0f
                    else (avgLevel * dbToLinear(c.levelDb.toDouble()).toFloat() * 0.9f).coerceIn(0f, 1f)
                }

                _telemetry.value = _telemetry.value.copy(
                    spectrumBars = spectrum,
                    masterLeftLevel = peakL.toFloat().coerceIn(0f, 1f),
                    masterRightLevel = peakR.toFloat().coerceIn(0f, 1f),
                    channelLevels = chLevels,
                    gainReductionDb = maxGainRedDb.toFloat()
                )
            }
        } finally {
            runCatching {
                audioTrack.stop()
                audioTrack.release()
            }
        }
    }

    private suspend fun coroutineContextIsActive(): Boolean {
        return kotlinx.coroutines.currentCoroutineContext().isActive
    }

    /**
     * Synthesizes a rich full-range musical demo groove (kick + sub bass + warm stereo pad + shimmer hi-hat)
     * spanning 38Hz to 16kHz so every EQ band, crossover slope, delay, and effect is clearly audible.
     */
    private fun synthesizeStudioGroove(t: Double): Pair<Double, Double> {
        val bpm = 112.0
        val beatDur = 60.0 / bpm
        val beatPos = t % beatDur
        val barIdx = ((t / beatDur).toInt()) % 4

        // 1. Punchy Kick + Sub Bass (42Hz - 95Hz)
        val kickFreq = 46.0 + 75.0 * exp(-beatPos * 26.0)
        val kick = sin(2.0 * PI * kickFreq * beatPos) * exp(-beatPos * 6.5) * 0.42

        val subNote = when (barIdx) {
            0 -> 55.0   // A1
            1 -> 65.41  // C2
            2 -> 73.42  // D2
            else -> 49.0 // G1
        }
        val subBass = (sin(2.0 * PI * subNote * t) + 0.35 * sin(4.0 * PI * subNote * t)) * 0.20

        // 2. Warm Stereo Mid-Range Chord Pad (220Hz - 2.4kHz)
        val root = subNote * 4.0
        val third = root * 1.1892
        val fifth = root * 1.4983
        val seventh = root * 1.7818
        val padL = (sin(2.0 * PI * root * t) +
            0.7 * sin(2.0 * PI * third * t + 0.3) +
            0.6 * sin(2.0 * PI * fifth * t) +
            0.4 * sin(2.0 * PI * seventh * t)) * 0.08
        val padR = (sin(2.0 * PI * root * t + 0.2) +
            0.7 * sin(2.0 * PI * third * t + 0.8) +
            0.6 * sin(2.0 * PI * fifth * t + 0.4) +
            0.4 * sin(2.0 * PI * seventh * t + 0.5)) * 0.08

        // 3. Crisp Pluck & High-Frequency Air (3.5kHz - 14kHz)
        val eighthPos = t % (beatDur * 0.5)
        val hatEnv = exp(-eighthPos * 42.0)
        val hatNoise = (sin(2.0 * PI * 6800.0 * t) * cos(2.0 * PI * 9400.0 * t) +
            sin(2.0 * PI * 12400.0 * t) * 0.5) * hatEnv * 0.14

        val arpFreq = root * (if ((t / (beatDur * 0.5)).toInt() % 2 == 0) 2.0 else 3.0)
        val arp = sin(2.0 * PI * arpFreq * t) * exp(-eighthPos * 9.0) * 0.11

        return (kick + subBass + padL + hatNoise + arp) to (kick + subBass + padR - hatNoise * 0.7 + arp * 0.9)
    }

    private fun dbToLinear(db: Double): Double = 10.0.pow(db / 20.0)
}
