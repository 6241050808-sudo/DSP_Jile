package com.example.data

import android.util.Base64
import com.example.dsp.AudioSource
import com.example.dsp.ChannelDelayConfig
import com.example.dsp.ChannelGroupMode
import com.example.dsp.CrossoverConfig
import com.example.dsp.DelayUnit
import com.example.dsp.DspChannel
import com.example.dsp.DspConfiguration
import com.example.dsp.EqBand
import com.example.dsp.EqFilterShape
import com.example.dsp.EqMode
import com.example.dsp.FilterSlope
import com.example.dsp.FilterType
import com.example.dsp.MasterEffects
import com.example.dsp.defaultChannels
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Lossless JSON & compressed share-code codec for saving, exporting, and sharing Jile DSP presets.
 */
object DspJsonCodec {

    private const val SHARE_PREFIX = "JILE-DSP-v1:"

    fun toJsonString(config: DspConfiguration): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("presetName", config.presetName)
        root.put("delayUnit", config.delayUnit.name)
        root.put("activeGroup", config.activeGroup.name)
        root.put("linkedPairs", JSONArray(config.linkedPairs.toList()))

        val fx = config.effects
        val fxObj = JSONObject().apply {
            put("masterVolumeDb", fx.masterVolumeDb.toDouble())
            put("masterMuted", fx.masterMuted)
            put("globalBypass", fx.globalBypass)
            put("inputSource", fx.inputSource.name)
            put("compressorEnabled", fx.compressorEnabled)
            put("compThresholdDb", fx.compThresholdDb.toDouble())
            put("compRatio", fx.compRatio.toDouble())
            put("attackMs", fx.attackMs)
            put("releaseMs", fx.releaseMs)
            put("dynamicBassDb", fx.dynamicBassDb.toDouble())
            put("reverbEnabled", fx.reverbEnabled)
            put("reverbMix", fx.reverbMix.toDouble())
            put("reverbRoomSize", fx.reverbRoomSize.toDouble())
            put("stereoWidth", fx.stereoWidth.toDouble())
            put("loudnessContour", fx.loudnessContour)
        }
        root.put("effects", fxObj)

        val chArray = JSONArray()
        config.channels.forEach { ch ->
            val chObj = JSONObject().apply {
                put("id", ch.id)
                put("code", ch.code)
                put("shortName", ch.shortName)
                put("fullName", ch.fullName)
                put("pairIndex", ch.pairIndex)
                put("levelDb", ch.levelDb.toDouble())
                put("muted", ch.muted)
                put("eqMode", ch.eqMode.name)
                put("eqBypass", ch.eqBypass)
                put("crossover", JSONObject().apply {
                    put("hpFreqHz", ch.crossover.hpFreqHz.toDouble())
                    put("hpType", ch.crossover.hpType.name)
                    put("hpSlope", ch.crossover.hpSlope.name)
                    put("lpFreqHz", ch.crossover.lpFreqHz.toDouble())
                    put("lpType", ch.crossover.lpType.name)
                    put("lpSlope", ch.crossover.lpSlope.name)
                })
                put("delay", JSONObject().apply {
                    put("distanceCm", ch.delay.distanceCm.toDouble())
                    put("additionalDelayMs", ch.delay.additionalDelayMs.toDouble())
                    put("phaseInverted", ch.delay.phaseInverted)
                })
                val bandsArr = JSONArray()
                ch.eqBands.forEach { b ->
                    bandsArr.put(JSONObject().apply {
                        put("index", b.index)
                        put("freqHz", b.freqHz.toDouble())
                        put("q", b.q.toDouble())
                        put("gainDb", b.gainDb.toDouble())
                        put("shape", b.shape.name)
                        put("enabled", b.enabled)
                    })
                }
                put("eqBands", bandsArr)
            }
            chArray.put(chObj)
        }
        root.put("channels", chArray)
        return root.toString(2)
    }

    fun fromJsonString(jsonText: String): Result<DspConfiguration> = runCatching {
        val root = JSONObject(jsonText)
        val presetName = root.optString("presetName", "Imported Preset")
        val delayUnit = enumOrDefault(root.optString("delayUnit"), DelayUnit.MS)
        val activeGroup = enumOrDefault(root.optString("activeGroup"), ChannelGroupMode.NONE)

        val linkedSet = mutableSetOf<Int>()
        val linkedArr = root.optJSONArray("linkedPairs")
        if (linkedArr != null) {
            for (i in 0 until linkedArr.length()) linkedSet += linkedArr.getInt(i)
        } else {
            linkedSet += setOf(0, 1, 2, 3)
        }

        val fxObj = root.optJSONObject("effects")
        val fx = if (fxObj != null) {
            MasterEffects(
                masterVolumeDb = fxObj.optDouble("masterVolumeDb", -3.0).toFloat(),
                masterMuted = fxObj.optBoolean("masterMuted", false),
                globalBypass = fxObj.optBoolean("globalBypass", false),
                inputSource = enumOrDefault(fxObj.optString("inputSource"), AudioSource.BUILT_IN_GROOVE),
                compressorEnabled = fxObj.optBoolean("compressorEnabled", true),
                compThresholdDb = fxObj.optDouble("compThresholdDb", -12.0).toFloat(),
                compRatio = fxObj.optDouble("compRatio", 3.0).toFloat(),
                attackMs = fxObj.optInt("attackMs", 15),
                releaseMs = fxObj.optInt("releaseMs", 120),
                dynamicBassDb = fxObj.optDouble("dynamicBassDb", 2.0).toFloat(),
                reverbEnabled = fxObj.optBoolean("reverbEnabled", false),
                reverbMix = fxObj.optDouble("reverbMix", 0.22).toFloat(),
                reverbRoomSize = fxObj.optDouble("reverbRoomSize", 0.45).toFloat(),
                stereoWidth = fxObj.optDouble("stereoWidth", 1.0).toFloat(),
                loudnessContour = fxObj.optBoolean("loudnessContour", false)
            )
        } else MasterEffects()

        val defaults = defaultChannels()
        val chArr = root.optJSONArray("channels")
        val channels = if (chArr != null && chArr.length() > 0) {
            (0 until chArr.length()).map { idx ->
                val chObj = chArr.getJSONObject(idx)
                val fallback = defaults.getOrElse(idx) { defaults.first() }
                val xObj = chObj.optJSONObject("crossover")
                val xover = if (xObj != null) {
                    CrossoverConfig(
                        hpFreqHz = xObj.optDouble("hpFreqHz", fallback.crossover.hpFreqHz.toDouble()).toFloat(),
                        hpType = enumOrDefault(xObj.optString("hpType"), fallback.crossover.hpType),
                        hpSlope = enumOrDefault(xObj.optString("hpSlope"), fallback.crossover.hpSlope),
                        lpFreqHz = xObj.optDouble("lpFreqHz", fallback.crossover.lpFreqHz.toDouble()).toFloat(),
                        lpType = enumOrDefault(xObj.optString("lpType"), fallback.crossover.lpType),
                        lpSlope = enumOrDefault(xObj.optString("lpSlope"), fallback.crossover.lpSlope)
                    )
                } else fallback.crossover

                val dObj = chObj.optJSONObject("delay")
                val delay = if (dObj != null) {
                    ChannelDelayConfig(
                        distanceCm = dObj.optDouble("distanceCm", 0.0).toFloat(),
                        additionalDelayMs = dObj.optDouble("additionalDelayMs", 0.0).toFloat(),
                        phaseInverted = dObj.optBoolean("phaseInverted", false)
                    )
                } else fallback.delay

                val bandsArr = chObj.optJSONArray("eqBands")
                val bands = if (bandsArr != null && bandsArr.length() == 10) {
                    (0 until 10).map { bIdx ->
                        val bObj = bandsArr.getJSONObject(bIdx)
                        EqBand(
                            index = bObj.optInt("index", bIdx + 1),
                            freqHz = bObj.optDouble("freqHz", fallback.eqBands[bIdx].freqHz.toDouble()).toFloat(),
                            q = bObj.optDouble("q", fallback.eqBands[bIdx].q.toDouble()).toFloat(),
                            gainDb = bObj.optDouble("gainDb", 0.0).toFloat(),
                            shape = enumOrDefault(bObj.optString("shape"), EqFilterShape.PEAKING),
                            enabled = bObj.optBoolean("enabled", true)
                        )
                    }
                } else fallback.eqBands

                DspChannel(
                    id = chObj.optInt("id", fallback.id),
                    code = chObj.optString("code", fallback.code),
                    shortName = chObj.optString("shortName", fallback.shortName),
                    fullName = chObj.optString("fullName", fallback.fullName),
                    pairIndex = chObj.optInt("pairIndex", fallback.pairIndex),
                    levelDb = chObj.optDouble("levelDb", 0.0).toFloat(),
                    muted = chObj.optBoolean("muted", false),
                    eqMode = enumOrDefault(chObj.optString("eqMode"), EqMode.PEQ),
                    eqBypass = chObj.optBoolean("eqBypass", false),
                    eqBands = bands,
                    crossover = xover,
                    delay = delay
                )
            }
        } else defaults

        DspConfiguration(
            presetName = presetName,
            delayUnit = delayUnit,
            channels = channels,
            linkedPairs = linkedSet,
            activeGroup = activeGroup,
            effects = fx
        )
    }

    fun encodeShareCode(config: DspConfiguration): String {
        val compactJson = JSONObject(toJsonString(config)).toString()
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { gz ->
            gz.write(compactJson.toByteArray(Charsets.UTF_8))
        }
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP or Base64.URL_SAFE)
        return "$SHARE_PREFIX$b64"
    }

    fun decodeShareInput(rawInput: String): Result<DspConfiguration> = runCatching {
        val trimmed = rawInput.trim()
        if (trimmed.startsWith(SHARE_PREFIX)) {
            val payload = trimmed.removePrefix(SHARE_PREFIX).trim()
            val compressed = Base64.decode(payload, Base64.URL_SAFE)
            val json = GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader(Charsets.UTF_8).readText()
            fromJsonString(json).getOrThrow()
        } else {
            val jsonStart = trimmed.indexOf('{')
            val jsonEnd = trimmed.lastIndexOf('}')
            require(jsonStart >= 0 && jsonEnd > jsonStart) { "รูปแบบไฟล์หรือโค้ดตั้งค่าไม่ถูกต้อง" }
            fromJsonString(trimmed.substring(jsonStart, jsonEnd + 1)).getOrThrow()
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, defaultVal: T): T {
        if (raw.isNullOrBlank()) return defaultVal
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(defaultVal)
    }
}
