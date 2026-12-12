package com.example.dsp

import kotlin.math.roundToInt

enum class FilterType(val displayName: String, val shortName: String) {
    BUTTERWORTH("Butterworth", "Butter"),
    LINKWITZ_RILEY("Linkwitz-Riley", "L-R"),
    BESSEL("Bessel", "Bessel")
}

enum class FilterSlope(val dbPerOct: Int, val label: String) {
    OFF(0, "OFF"),
    DB_6(6, "6dB/Oct"),
    DB_12(12, "12dB/Oct"),
    DB_18(18, "18dB/Oct"),
    DB_24(24, "24dB/Oct"),
    DB_30(30, "30dB/Oct"),
    DB_36(36, "36dB/Oct"),
    DB_42(42, "42dB/Oct"),
    DB_48(48, "48dB/Oct")
}

enum class EqFilterShape(val label: String) {
    PEAKING("Peak"),
    LOW_SHELF("LowShelf"),
    HIGH_SHELF("HighShelf")
}

enum class EqMode(val label: String) {
    PEQ("PEQ Mode"),
    GEQ("GEQ Mode")
}

enum class DelayUnit(val label: String) {
    MS("MS"),
    CM("CM"),
    INCH("INCH")
}

/**
 * Hardware input source selected on Jile DSP unit.
 */
enum class AudioSource(val label: String) {
    BT_AUDIO("BT Audio (A2DP)"),
    USB("USB"),
    AUX("AUX"),
    OPTICAL("Optical")
}

/**
 * Real-time RTA Spectrum input source on smartphone:
 * - DEVICE_MUSIC: reads FFT from currently playing music on the phone (Visualizer session 0)
 * - MICROPHONE: reads live audio directly from the mobile microphone (AudioRecord)
 */
enum class SpectrumSource(val label: String, val shortLabel: String) {
    DEVICE_MUSIC("เพลงที่กำลังเล่นในเครื่อง", "เพลงในเครื่อง"),
    MICROPHONE("ไมโครโฟนจากมือถือโดยตรง", "ไมค์มือถือ")
}

enum class RtaSmoothing(val label: String, val alpha: Float) {
    FAST("เร็ว", 0.25f),
    MEDIUM("กลาง", 0.55f),
    SLOW("นุ่มนวล", 0.80f)
}

data class EqBand(
    val index: Int, // 1..10
    val freqHz: Float,
    val q: Float,
    val gainDb: Float,
    val shape: EqFilterShape = EqFilterShape.PEAKING,
    val enabled: Boolean = true
)

data class CrossoverConfig(
    val hpFreqHz: Float = 80f,
    val hpType: FilterType = FilterType.BUTTERWORTH,
    val hpSlope: FilterSlope = FilterSlope.DB_12,
    val lpFreqHz: Float = 20000f,
    val lpType: FilterType = FilterType.BUTTERWORTH,
    val lpSlope: FilterSlope = FilterSlope.OFF
)

data class ChannelDelayConfig(
    val distanceCm: Float = 0f,
    val additionalDelayMs: Float = 0f,
    val phaseInverted: Boolean = false
) {
    /** Speed of sound ~343 m/s => 34.3 cm/ms */
    val distanceDelayMs: Float
        get() = (distanceCm / 34.3f).coerceIn(0f, 30f)

    val totalDelayMs: Float
        get() = (distanceDelayMs + additionalDelayMs).coerceIn(0f, 50f)

    fun distanceInUnit(unit: DelayUnit): Float = when (unit) {
        DelayUnit.MS -> totalDelayMs
        DelayUnit.CM -> distanceCm + additionalDelayMs * 34.3f
        DelayUnit.INCH -> (distanceCm + additionalDelayMs * 34.3f) / 2.54f
    }
}

/**
 * 2.1 Channel DSP model:
 * 0 = L (Main Left)
 * 1 = R (Main Right)
 * 2 = SUB (Subwoofer)
 */
data class DspChannel(
    val id: Int, // 0=L, 1=R, 2=SUB
    val code: String, // "L", "R", "SUB"
    val shortName: String,
    val fullName: String,
    val levelDb: Float = 0f, // -60..+6 dB
    val muted: Boolean = false,
    val eqMode: EqMode = EqMode.PEQ,
    val eqBypass: Boolean = false,
    val eqBands: List<EqBand> = defaultEqBands(),
    val crossover: CrossoverConfig = CrossoverConfig(),
    val delay: ChannelDelayConfig = ChannelDelayConfig()
)

data class MasterEffects(
    val masterVolumeDb: Float = -3f,
    val masterMuted: Boolean = false,
    val globalBypass: Boolean = false,
    val inputSource: AudioSource = AudioSource.BT_AUDIO,
    val compressorEnabled: Boolean = true,
    val compThresholdDb: Float = -12f,
    val compRatio: Float = 3.0f,
    val attackMs: Int = 15,
    val releaseMs: Int = 120,
    val dynamicBassDb: Float = 2.0f,
    val reverbEnabled: Boolean = false,
    val reverbMix: Float = 0.22f,
    val reverbRoomSize: Float = 0.45f,
    val stereoWidth: Float = 1.0f,
    val loudnessContour: Boolean = false
)

data class DspConfiguration(
    val presetId: Long = 1L,
    val presetName: String = "SQ 2.1 Reference",
    val delayUnit: DelayUnit = DelayUnit.MS,
    val channels: List<DspChannel> = default21Channels(),
    val linkLR: Boolean = true,
    val effects: MasterEffects = MasterEffects()
)

data class AudioTelemetry(
    val spectrumBars: FloatArray = FloatArray(32),
    val masterLeftLevel: Float = 0f,
    val masterRightLevel: Float = 0f,
    val channelLevels: FloatArray = FloatArray(3), // L, R, SUB
    val gainReductionDb: Float = 0f,
    val spectrumSource: SpectrumSource = SpectrumSource.DEVICE_MUSIC,
    val isRtaActive: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val rtaStatusNote: String? = null
)

val STANDARD_10_BAND_FREQS = listOf(
    39.4f, 80.3f, 125f, 315f, 630f, 1000f, 4000f, 8000f, 12000f, 16000f
)

fun defaultEqBands(gains: List<Float> = List(10) { 0f }): List<EqBand> =
    STANDARD_10_BAND_FREQS.mapIndexed { idx, freq ->
        EqBand(
            index = idx + 1,
            freqHz = freq,
            q = if (idx == 0) 2.5f else 1.41f,
            gainDb = gains.getOrElse(idx) { 0f },
            shape = EqFilterShape.PEAKING,
            enabled = true
        )
    }

fun default21Channels(): List<DspChannel> {
    val subBands = defaultEqBands(listOf(2.5f, 1.5f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f))
    return listOf(
        DspChannel(
            id = 0,
            code = "L",
            shortName = "Left",
            fullName = "Main Left (2.1)",
            levelDb = 0f,
            crossover = CrossoverConfig(
                hpFreqHz = 80f, hpType = FilterType.BUTTERWORTH, hpSlope = FilterSlope.DB_18,
                lpFreqHz = 20000f, lpType = FilterType.BUTTERWORTH, lpSlope = FilterSlope.OFF
            ),
            delay = ChannelDelayConfig(distanceCm = 100f, additionalDelayMs = 0f)
        ),
        DspChannel(
            id = 1,
            code = "R",
            shortName = "Right",
            fullName = "Main Right (2.1)",
            levelDb = 0f,
            crossover = CrossoverConfig(
                hpFreqHz = 80f, hpType = FilterType.BUTTERWORTH, hpSlope = FilterSlope.DB_18,
                lpFreqHz = 20000f, lpType = FilterType.BUTTERWORTH, lpSlope = FilterSlope.OFF
            ),
            delay = ChannelDelayConfig(distanceCm = 140f, additionalDelayMs = 0f)
        ),
        DspChannel(
            id = 2,
            code = "SUB",
            shortName = "Subwoofer",
            fullName = "Subwoofer (.1)",
            levelDb = 1.5f,
            eqBands = subBands,
            crossover = CrossoverConfig(
                hpFreqHz = 28f, hpType = FilterType.BUTTERWORTH, hpSlope = FilterSlope.DB_24,
                lpFreqHz = 80f, lpType = FilterType.LINKWITZ_RILEY, lpSlope = FilterSlope.DB_24
            ),
            delay = ChannelDelayConfig(distanceCm = 200f, additionalDelayMs = 0f)
        )
    )
}

fun formatFrequency(hz: Float): String = when {
    hz >= 10000f -> "${(hz / 1000f).let { ((it * 10f).roundToInt() / 10f) }}k"
    hz >= 1000f -> "${((hz / 100f).roundToInt() / 10f)}k"
    hz >= 100f -> "${hz.roundToInt()}"
    else -> "${((hz * 10f).roundToInt() / 10f)}"
}
