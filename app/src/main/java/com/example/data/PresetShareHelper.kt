package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.dsp.DspConfiguration
import java.io.File

object PresetShareHelper {

    fun copyShareCodeToClipboard(context: Context, config: DspConfiguration): String {
        val code = DspJsonCodec.encodeShareCode(config)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Jile DSP Preset", code))
        return code
    }

    fun sharePresetTextAndCode(context: Context, config: DspConfiguration) {
        val code = DspJsonCodec.encodeShareCode(config)
        val summary = buildString {
            appendLine("Jile DSP Tune Preset: ${config.presetName}")
            appendLine("คัดลอกโค้ดด้านล่างไปวางในเมนู Import ของแอพ Jile DSP Tune:")
            appendLine()
            appendLine(code)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Jile DSP Preset - ${config.presetName}")
            putExtra(Intent.EXTRA_TEXT, summary)
        }
        val chooser = Intent.createChooser(intent, "แชร์การตั้งค่าเสียง (${config.presetName})")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun sharePresetFile(context: Context, config: DspConfiguration): Result<Unit> = runCatching {
        val safeName = config.presetName
            .replace(Regex("[^a-zA-Z0-9ก-๙_-]"), "_")
            .ifBlank { "jile_preset" }
        val cacheDir = File(context.cacheDir, "presets").apply { mkdirs() }
        val outFile = File(cacheDir, "$safeName.jiledsp")
        outFile.writeText(DspJsonCodec.toJsonString(config), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Jile DSP Preset: ${config.presetName}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "ส่งไฟล์จูนเสียง (.jiledsp)")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
