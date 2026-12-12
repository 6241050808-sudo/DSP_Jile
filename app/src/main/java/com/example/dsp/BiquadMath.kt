package com.example.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Double-precision Biquad filter section using Robert Bristow-Johnson's Audio EQ Cookbook
 * and exact Butterworth / Linkwitz-Riley / Bessel cascaded crossover pole Q tables.
 */
data class BiquadCoefficients(
    val b0: Double,
    val b1: Double,
    val b2: Double,
    val a1: Double,
    val a2: Double
) {
    companion object {
        val UNITY = BiquadCoefficients(1.0, 0.0, 0.0, 0.0, 0.0)
    }
}

class BiquadState {
    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    fun process(input: Double, c: BiquadCoefficients): Double {
        val y = c.b0 * input + c.b1 * x1 + c.b2 * x2 - c.a1 * y1 - c.a2 * y2
        x2 = x1
        x1 = input
        y2 = y1
        y1 = if (y.isFinite()) y else 0.0
        return y1
    }

    fun reset() {
        x1 = 0.0
        x2 = 0.0
        y1 = 0.0
        y2 = 0.0
    }
}

object BiquadMath {

    fun designPeaking(fs: Double, freqHz: Double, q: Double, gainDb: Double): BiquadCoefficients {
        if (kotlin.math.abs(gainDb) < 0.01) return BiquadCoefficients.UNITY
        val f = freqHz.coerceIn(12.0, fs * 0.45)
        val safeQ = q.coerceIn(0.25, 24.0)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * f / fs
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * safeQ)

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / a
        return normalize(b0, b1, b2, a0, a1, a2)
    }

    fun designLowShelf(fs: Double, freqHz: Double, q: Double, gainDb: Double): BiquadCoefficients {
        if (kotlin.math.abs(gainDb) < 0.01) return BiquadCoefficients.UNITY
        val f = freqHz.coerceIn(12.0, fs * 0.45)
        val safeQ = q.coerceIn(0.25, 8.0)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * f / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * safeQ)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        val a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
        val a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
        return normalize(b0, b1, b2, a0, a1, a2)
    }

    fun designHighShelf(fs: Double, freqHz: Double, q: Double, gainDb: Double): BiquadCoefficients {
        if (kotlin.math.abs(gainDb) < 0.01) return BiquadCoefficients.UNITY
        val f = freqHz.coerceIn(12.0, fs * 0.45)
        val safeQ = q.coerceIn(0.25, 8.0)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * f / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * safeQ)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        val a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
        val a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
        return normalize(b0, b1, b2, a0, a1, a2)
    }

    fun designSecondOrderHpf(fs: Double, freqHz: Double, q: Double): BiquadCoefficients {
        val f = freqHz.coerceIn(12.0, fs * 0.46)
        val w0 = 2.0 * PI * f / fs
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q.coerceIn(0.3, 12.0))
        val b0 = (1.0 + cosW0) / 2.0
        val b1 = -(1.0 + cosW0)
        val b2 = (1.0 + cosW0) / 2.0
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha
        return normalize(b0, b1, b2, a0, a1, a2)
    }

    fun designSecondOrderLpf(fs: Double, freqHz: Double, q: Double): BiquadCoefficients {
        val f = freqHz.coerceIn(12.0, fs * 0.46)
        val w0 = 2.0 * PI * f / fs
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q.coerceIn(0.3, 12.0))
        val b0 = (1.0 - cosW0) / 2.0
        val b1 = 1.0 - cosW0
        val b2 = (1.0 - cosW0) / 2.0
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha
        return normalize(b0, b1, b2, a0, a1, a2)
    }

    fun designFirstOrderHpf(fs: Double, freqHz: Double): BiquadCoefficients {
        val f = freqHz.coerceIn(12.0, fs * 0.46)
        val k = kotlin.math.tan(PI * f / fs)
        val norm = 1.0 / (1.0 + k)
        return BiquadCoefficients(
            b0 = norm,
            b1 = -norm,
            b2 = 0.0,
            a1 = (k - 1.0) * norm,
            a2 = 0.0
        )
    }

    fun designFirstOrderLpf(fs: Double, freqHz: Double): BiquadCoefficients {
        val f = freqHz.coerceIn(12.0, fs * 0.46)
        val k = kotlin.math.tan(PI * f / fs)
        val norm = 1.0 / (1.0 + k)
        return BiquadCoefficients(
            b0 = k * norm,
            b1 = k * norm,
            b2 = 0.0,
            a1 = (k - 1.0) * norm,
            a2 = 0.0
        )
    }

    /**
     * Generates a cascade of 1st and 2nd-order filter sections for slopes 6dB/Oct up to 48dB/Oct
     * supporting Butterworth, Linkwitz-Riley, and Bessel alignments.
     */
    fun designCrossoverCascade(
        fs: Double,
        freqHz: Float,
        type: FilterType,
        slope: FilterSlope,
        isHighPass: Boolean
    ): List<BiquadCoefficients> {
        if (slope == FilterSlope.OFF) return emptyList()
        val order = slope.dbPerOct / 6
        val f = freqHz.toDouble()
        val sections = mutableListOf<BiquadCoefficients>()

        fun add1st() {
            sections += if (isHighPass) designFirstOrderHpf(fs, f) else designFirstOrderLpf(fs, f)
        }

        fun add2nd(q: Double) {
            sections += if (isHighPass) designSecondOrderHpf(fs, f, q) else designSecondOrderLpf(fs, f, q)
        }

        when (type) {
            FilterType.LINKWITZ_RILEY -> {
                // Linkwitz-Riley cascades pairs of Butterworth filters of half order
                when (order) {
                    1 -> add1st()
                    2 -> { add1st(); add1st() } // LR2 = two 1st-order (Q=0.5)
                    3 -> { add1st(); add2nd(0.7071) }
                    4 -> { add2nd(0.7071); add2nd(0.7071) } // LR4
                    5 -> { add1st(); add2nd(0.7071); add2nd(0.7071) }
                    6 -> {
                        // LR6 = two 3rd-order Butterworth
                        add1st(); add1st(); add2nd(1.0); add2nd(1.0)
                    }
                    7 -> { add1st(); add2nd(0.5412); add2nd(1.3066); add2nd(0.7071) }
                    8 -> {
                        // LR8 = two 4th-order Butterworth
                        add2nd(0.5412); add2nd(1.3066)
                        add2nd(0.5412); add2nd(1.3066)
                    }
                }
            }
            FilterType.BESSEL -> {
                val besselQs = when (order) {
                    1 -> emptyList()
                    2 -> listOf(0.5773)
                    3 -> listOf(0.6910)
                    4 -> listOf(0.5219, 0.8055)
                    5 -> listOf(0.5635, 0.9165)
                    6 -> listOf(0.5103, 0.6112, 1.0234)
                    7 -> listOf(0.5324, 0.6608, 1.1263)
                    8 -> listOf(0.5060, 0.5596, 0.7109, 1.2257)
                    else -> emptyList()
                }
                if (order % 2 == 1) add1st()
                besselQs.forEach { add2nd(it) }
            }
            FilterType.BUTTERWORTH -> {
                if (order % 2 == 1) add1st()
                val pairs = order / 2
                for (k in 0 until pairs) {
                    val angle = PI * (2.0 * k + 1.0 + (if (order % 2 == 1) 1.0 else 0.0)) / (2.0 * order)
                    val q = (1.0 / (2.0 * cos(angle))).coerceIn(0.5, 10.0)
                    add2nd(q)
                }
            }
        }
        return sections
    }

    fun buildChannelSections(channel: DspChannel, fs: Double = 44100.0): List<BiquadCoefficients> {
        val list = mutableListOf<BiquadCoefficients>()
        list += designCrossoverCascade(
            fs, channel.crossover.hpFreqHz, channel.crossover.hpType, channel.crossover.hpSlope, isHighPass = true
        )
        list += designCrossoverCascade(
            fs, channel.crossover.lpFreqHz, channel.crossover.lpType, channel.crossover.lpSlope, isHighPass = false
        )
        if (!channel.eqBypass) {
            channel.eqBands.forEach { band ->
                if (band.enabled && kotlin.math.abs(band.gainDb) >= 0.05f) {
                    list += when (band.shape) {
                        EqFilterShape.PEAKING -> designPeaking(fs, band.freqHz.toDouble(), band.q.toDouble(), band.gainDb.toDouble())
                        EqFilterShape.LOW_SHELF -> designLowShelf(fs, band.freqHz.toDouble(), band.q.toDouble(), band.gainDb.toDouble())
                        EqFilterShape.HIGH_SHELF -> designHighShelf(fs, band.freqHz.toDouble(), band.q.toDouble(), band.gainDb.toDouble())
                    }
                }
            }
        }
        return list
    }

    /**
     * Evaluates exact magnitude in dB at a target frequency for a list of biquad sections.
     */
    fun evaluateMagnitudeDb(
        sections: List<BiquadCoefficients>,
        fs: Double,
        freqHz: Double
    ): Float {
        if (sections.isEmpty()) return 0f
        val w = 2.0 * PI * freqHz / fs
        val cosW = cos(w)
        val sinW = sin(w)
        val cos2W = cos(2.0 * w)
        val sin2W = sin(2.0 * w)

        var magSqTotal = 1.0
        for (c in sections) {
            val numRe = c.b0 + c.b1 * cosW + c.b2 * cos2W
            val numIm = -c.b1 * sinW - c.b2 * sin2W
            val denRe = 1.0 + c.a1 * cosW + c.a2 * cos2W
            val denIm = -c.a1 * sinW - c.a2 * sin2W
            val numSq = numRe * numRe + numIm * numIm
            val denSq = (denRe * denRe + denIm * denIm).coerceAtLeast(1e-18)
            magSqTotal *= (numSq / denSq)
        }
        val db = 10.0 * log10(magSqTotal.coerceAtLeast(1e-12))
        return db.toFloat().coerceIn(-48f, 30f)
    }

    private fun normalize(
        b0: Double,
        b1: Double,
        b2: Double,
        a0: Double,
        a1: Double,
        a2: Double
    ): BiquadCoefficients {
        val inv = 1.0 / a0
        return BiquadCoefficients(
            b0 = b0 * inv,
            b1 = b1 * inv,
            b2 = b2 * inv,
            a1 = a1 * inv,
            a2 = a2 * inv
        )
    }
}
