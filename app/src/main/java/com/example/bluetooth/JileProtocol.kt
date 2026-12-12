package com.example.bluetooth

import com.example.dsp.ChannelDelayConfig
import com.example.dsp.CrossoverConfig
import com.example.dsp.DspChannel
import com.example.dsp.DspConfiguration
import com.example.dsp.EqBand
import com.example.dsp.MasterEffects
import kotlin.math.roundToInt

/**
 * Framed binary communication protocol for Jile Car Audio DSP hardware over Bluetooth SPP / BLE GATT.
 * Frame format: [0xAA, 0x55, LENGTH, CMD, CHANNEL_ID, ...PAYLOAD, CHECKSUM_XOR]
 */
object JileProtocol {

    const val HEADER_1: Byte = 0xAA.toByte()
    const val HEADER_2: Byte = 0x55.toByte()

    const val CMD_HANDSHAKE: Byte = 0x01
    const val CMD_REQUEST_INFO: Byte = 0x02
    const val CMD_SET_MASTER: Byte = 0x10
    const val CMD_SET_CROSSOVER: Byte = 0x20
    const val CMD_SET_PEQ_BAND: Byte = 0x30
    const val CMD_SET_DELAY_PHASE: Byte = 0x40
    const val CMD_SET_CHANNEL_OUT: Byte = 0x50
    const val CMD_SET_EFFECTS: Byte = 0x60
    const val CMD_SAVE_SLOT: Byte = 0x70
    const val CMD_RECALL_SLOT: Byte = 0x71

    fun buildPacket(cmd: Byte, channelId: Int, payload: ByteArray): ByteArray {
        val length = (2 + payload.size).coerceIn(2, 250) // CMD + CH + payload
        val frame = ByteArray(4 + payload.size + 2)
        frame[0] = HEADER_1
        frame[1] = HEADER_2
        frame[2] = length.toByte()
        frame[3] = cmd
        frame[4] = channelId.coerceIn(0, 255).toByte()
        payload.copyInto(frame, destinationOffset = 5)
        var xor = 0
        for (i in 2 until frame.size - 1) {
            xor = xor xor (frame[i].toInt() and 0xFF)
        }
        frame[frame.size - 1] = xor.toByte()
        return frame
    }

    fun verifyPacket(frame: ByteArray): Boolean {
        if (frame.size < 6) return false
        if (frame[0] != HEADER_1 || frame[1] != HEADER_2) return false
        val expectedLen = frame[2].toInt() and 0xFF
        if (frame.size != expectedLen + 4) return false
        var xor = 0
        for (i in 2 until frame.size - 1) {
            xor = xor xor (frame[i].toInt() and 0xFF)
        }
        return frame[frame.size - 1] == xor.toByte()
    }

    fun handshakePacket(): ByteArray = buildPacket(CMD_HANDSHAKE, 0xFF, byteArrayOf(0x4A, 0x49, 0x4C, 0x45)) // "JILE"

    fun masterPacket(fx: MasterEffects): ByteArray {
        val volScaled = (fx.masterVolumeDb * 10f).roundToInt().coerceIn(-600, 120)
        val payload = byteArrayOf(
            ((volScaled shr 8) and 0xFF).toByte(),
            (volScaled and 0xFF).toByte(),
            if (fx.masterMuted) 1 else 0,
            if (fx.globalBypass) 1 else 0,
            fx.inputSource.ordinal.toByte()
        )
        return buildPacket(CMD_SET_MASTER, 0xFF, payload)
    }

    fun crossoverPacket(channelId: Int, xover: CrossoverConfig): ByteArray {
        val hpF = xover.hpFreqHz.roundToInt().coerceIn(16, 20000)
        val lpF = xover.lpFreqHz.roundToInt().coerceIn(16, 20000)
        val payload = byteArrayOf(
            ((hpF shr 8) and 0xFF).toByte(),
            (hpF and 0xFF).toByte(),
            xover.hpType.ordinal.toByte(),
            xover.hpSlope.ordinal.toByte(),
            ((lpF shr 8) and 0xFF).toByte(),
            (lpF and 0xFF).toByte(),
            xover.lpType.ordinal.toByte(),
            xover.lpSlope.ordinal.toByte()
        )
        return buildPacket(CMD_SET_CROSSOVER, channelId, payload)
    }

    fun peqBandPacket(channelId: Int, band: EqBand): ByteArray {
        val freq = band.freqHz.roundToInt().coerceIn(16, 20000)
        val qScaled = (band.q * 100f).roundToInt().coerceIn(25, 2400)
        val gainScaled = (band.gainDb * 10f).roundToInt().coerceIn(-180, 180)
        val payload = byteArrayOf(
            (band.index - 1).coerceIn(0, 9).toByte(),
            ((freq shr 8) and 0xFF).toByte(),
            (freq and 0xFF).toByte(),
            ((qScaled shr 8) and 0xFF).toByte(),
            (qScaled and 0xFF).toByte(),
            ((gainScaled shr 8) and 0xFF).toByte(),
            (gainScaled and 0xFF).toByte(),
            band.shape.ordinal.toByte(),
            if (band.enabled) 1 else 0
        )
        return buildPacket(CMD_SET_PEQ_BAND, channelId, payload)
    }

    fun delayPhasePacket(channelId: Int, delay: ChannelDelayConfig): ByteArray {
        val msScaled = (delay.totalDelayMs * 100f).roundToInt().coerceIn(0, 5000)
        val payload = byteArrayOf(
            ((msScaled shr 8) and 0xFF).toByte(),
            (msScaled and 0xFF).toByte(),
            if (delay.phaseInverted) 1 else 0
        )
        return buildPacket(CMD_SET_DELAY_PHASE, channelId, payload)
    }

    fun channelOutputPacket(channel: DspChannel): ByteArray {
        val levelScaled = (channel.levelDb * 10f).roundToInt().coerceIn(-600, 60)
        val payload = byteArrayOf(
            ((levelScaled shr 8) and 0xFF).toByte(),
            (levelScaled and 0xFF).toByte(),
            if (channel.muted) 1 else 0
        )
        return buildPacket(CMD_SET_CHANNEL_OUT, channel.id, payload)
    }

    fun effectsPacket(fx: MasterEffects): ByteArray {
        val thresh = fx.compThresholdDb.roundToInt().coerceIn(-40, 0)
        val ratioScaled = (fx.compRatio * 10f).roundToInt().coerceIn(10, 120)
        val dynBass = (fx.dynamicBassDb * 10f).roundToInt().coerceIn(0, 120)
        val revMix = (fx.reverbMix * 100f).roundToInt().coerceIn(0, 100)
        val width = (fx.stereoWidth * 100f).roundToInt().coerceIn(0, 200)
        val payload = byteArrayOf(
            if (fx.compressorEnabled) 1 else 0,
            thresh.toByte(),
            ratioScaled.toByte(),
            fx.attackMs.coerceIn(1, 200).toByte(),
            (fx.releaseMs / 10).coerceIn(1, 100).toByte(),
            dynBass.toByte(),
            if (fx.reverbEnabled) 1 else 0,
            revMix.toByte(),
            width.toByte(),
            if (fx.loudnessContour) 1 else 0
        )
        return buildPacket(CMD_SET_EFFECTS, 0xFF, payload)
    }

    fun saveSlotPacket(slot: Int): ByteArray = buildPacket(CMD_SAVE_SLOT, 0xFF, byteArrayOf(slot.coerceIn(1, 6).toByte()))

    fun recallSlotPacket(slot: Int): ByteArray = buildPacket(CMD_RECALL_SLOT, 0xFF, byteArrayOf(slot.coerceIn(1, 6).toByte()))

    fun buildFullSyncPackets(config: DspConfiguration): List<ByteArray> {
        val packets = mutableListOf<ByteArray>()
        packets += masterPacket(config.effects)
        packets += effectsPacket(config.effects)
        config.channels.forEach { ch ->
            packets += crossoverPacket(ch.id, ch.crossover)
            ch.eqBands.forEach { band ->
                packets += peqBandPacket(ch.id, band)
            }
            packets += delayPhasePacket(ch.id, ch.delay)
            packets += channelOutputPacket(ch)
        }
        return packets
    }

    fun toHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
}
