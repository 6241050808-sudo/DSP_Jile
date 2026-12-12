package com.example

import com.example.bluetooth.JileProtocol
import com.example.dsp.AudioSource
import com.example.dsp.BiquadMath
import com.example.dsp.BiquadState
import com.example.dsp.ChannelDelayConfig
import com.example.dsp.DspConfiguration
import com.example.dsp.EqBand
import com.example.dsp.FilterSlope
import com.example.dsp.FilterType
import com.example.dsp.RtaSmoothing
import com.example.dsp.SpectrumSource
import com.example.ui.theme.DspThemeId
import com.example.ui.theme.paletteForTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `default configuration uses 2_1 channel topology and live spectrum modes`() {
        val cfg = DspConfiguration()
        assertEquals(3, cfg.channels.size)
        assertEquals(listOf("L", "R", "SUB"), cfg.channels.map { it.code })
        assertTrue(cfg.linkLR)
        assertEquals(AudioSource.BT_AUDIO, cfg.effects.inputSource)
        assertFalse(AudioSource.entries.any { it.name == "BUILT_IN_GROOVE" || it.name == "AUDIO_FILE" })
        assertEquals(listOf(SpectrumSource.DEVICE_MUSIC, SpectrumSource.MICROPHONE), SpectrumSource.entries)
        assertEquals(3, RtaSmoothing.entries.size)
    }

    @Test
    fun `five curated themes resolve valid palettes`() {
        assertEquals(5, DspThemeId.entries.size)
        DspThemeId.entries.forEach { themeId ->
            val p = paletteForTheme(themeId)
            assertEquals(3, p.channelColors.size)
        }
    }

    @Test
    fun `biquad peaking EQ boosts target frequency accurately`() {
        val coeff = BiquadMath.designPeaking(fs = 44100.0, freqHz = 1000.0, q = 2.0, gainDb = 6.0)
        val magAt1k = BiquadMath.evaluateMagnitudeDb(listOf(coeff), 44100.0, 1000.0)
        val magAt100 = BiquadMath.evaluateMagnitudeDb(listOf(coeff), 44100.0, 100.0)
        assertEquals(6.0f, magAt1k, 0.25f)
        assertTrue(magAt100 < 0.5f)
    }

    @Test
    fun `crossover 24dB Linkwitz-Riley attenuates below cutoff`() {
        val sections = BiquadMath.designCrossoverCascade(
            fs = 44100.0,
            freqHz = 100f,
            type = FilterType.LINKWITZ_RILEY,
            slope = FilterSlope.DB_24,
            isHighPass = true
        )
        assertEquals(2, sections.size)
        val at100 = BiquadMath.evaluateMagnitudeDb(sections, 44100.0, 100.0)
        val at50 = BiquadMath.evaluateMagnitudeDb(sections, 44100.0, 50.0)
        val at1000 = BiquadMath.evaluateMagnitudeDb(sections, 44100.0, 1000.0)
        assertEquals(-6.0f, at100, 0.4f)
        assertTrue("Expected at least -22dB one octave below 24dB/oct HPF, got $at50", at50 < -22.0f)
        assertEquals(0.0f, at1000, 0.2f)
    }

    @Test
    fun `biquad state remains finite over long stream`() {
        val coeff = BiquadMath.designPeaking(44100.0, 40.0, 12.0, 12.0)
        val state = BiquadState()
        var last = 0.0
        repeat(2000) { i ->
            val input = kotlin.math.sin(2.0 * Math.PI * 40.0 * i / 44100.0) * 0.5
            last = state.process(input, coeff)
        }
        assertTrue(last.isFinite())
    }

    @Test
    fun `time alignment distance converts to ms accurately`() {
        val delay = ChannelDelayConfig(distanceCm = 171.5f, additionalDelayMs = 1.0f)
        assertEquals(6.0f, delay.totalDelayMs, 0.02f)
    }

    @Test
    fun `jile bluetooth protocol frames verify checksum correctly for 2_1`() {
        val pkt = JileProtocol.peqBandPacket(
            channelId = 2,
            band = EqBand(index = 3, freqHz = 630f, q = 2.5f, gainDb = -4.5f, enabled = true)
        )
        assertTrue(JileProtocol.verifyPacket(pkt))
        val corrupted = pkt.copyOf()
        corrupted[corrupted.size - 1] = (corrupted.last().toInt() xor 0xFF).toByte()
        assertFalse(JileProtocol.verifyPacket(corrupted))

        val fullSync = JileProtocol.buildFullSyncPackets(DspConfiguration())
        assertTrue(fullSync.isNotEmpty())
        assertTrue(fullSync.all { JileProtocol.verifyPacket(it) })
    }
}
