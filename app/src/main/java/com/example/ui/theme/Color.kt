package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class DspThemeId(
    val titleTh: String,
    val subtitleTh: String,
    val isLight: Boolean
) {
    OBSIDIAN_AMBER("Obsidian Amber", "ดำด้านคลาสสิก + แอมเบอร์ (ค่าเริ่มต้น)", false),
    CYBER_CYAN("Cyber Neon Cyan", "น้ำเงินเข้ม + ฟ้าไซเบอร์นีออน", false),
    EMERALD_MATRIX("Emerald Matrix", "ดำออสซิลโลสโคป + เขียวฟอสเฟอร์", false),
    CRIMSON_CARBON("Crimson Carbon", "คาร์บอนสปอร์ต + แดงคริมสัน", false),
    PEARL_STUDIO("Pearl Studio Light", "โทนสว่างสำหรับจูนกลางแจ้ง", true)
}

data class DspPalette(
    val id: DspThemeId,
    val background: Color,
    val surface: Color,
    val panel: Color,
    val panelElevated: Color,
    val border: Color,
    val primary: Color,
    val primaryBright: Color,
    val primaryDim: Color,
    val secondary: Color,
    val gridGreen: Color,
    val tertiary: Color,
    val tertiaryDim: Color,
    val danger: Color,
    val warning: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val channelColors: List<Color> // L, R, SUB
)

fun paletteForTheme(id: DspThemeId): DspPalette = when (id) {
    DspThemeId.OBSIDIAN_AMBER -> DspPalette(
        id = id,
        background = Color(0xFF0B0E12),
        surface = Color(0xFF12171D),
        panel = Color(0xFF192028),
        panelElevated = Color(0xFF212A35),
        border = Color(0xFF2D3846),
        primary = Color(0xFFFF7A1A),
        primaryBright = Color(0xFFFF9B47),
        primaryDim = Color(0xFF5A2B09),
        secondary = Color(0xFF19E67A),
        gridGreen = Color(0xFF1C5E3A),
        tertiary = Color(0xFF38BDF8),
        tertiaryDim = Color(0xFF0E3A4E),
        danger = Color(0xFFEF4444),
        warning = Color(0xFFFACC15),
        textPrimary = Color(0xFFF1F5F9),
        textSecondary = Color(0xFF94A3B8),
        textMuted = Color(0xFF64748B),
        channelColors = listOf(Color(0xFFFF7A1A), Color(0xFF38BDF8), Color(0xFF19E67A))
    )

    DspThemeId.CYBER_CYAN -> DspPalette(
        id = id,
        background = Color(0xFF060A14),
        surface = Color(0xFF0C1324),
        panel = Color(0xFF131D33),
        panelElevated = Color(0xFF1B2845),
        border = Color(0xFF283B63),
        primary = Color(0xFF00E5FF),
        primaryBright = Color(0xFF67F3FF),
        primaryDim = Color(0xFF084252),
        secondary = Color(0xFFFF2E93),
        gridGreen = Color(0xFF174569),
        tertiary = Color(0xFFA78BFA),
        tertiaryDim = Color(0xFF2E1E59),
        danger = Color(0xFFFF4D6D),
        warning = Color(0xFFFDE047),
        textPrimary = Color(0xFFF0F9FF),
        textSecondary = Color(0xFF93C5FD),
        textMuted = Color(0xFF64748B),
        channelColors = listOf(Color(0xFF00E5FF), Color(0xFFA78BFA), Color(0xFFFF2E93))
    )

    DspThemeId.EMERALD_MATRIX -> DspPalette(
        id = id,
        background = Color(0xFF060D09),
        surface = Color(0xFF0B1610),
        panel = Color(0xFF112118),
        panelElevated = Color(0xFF182E22),
        border = Color(0xFF234533),
        primary = Color(0xFF00E676),
        primaryBright = Color(0xFF69F0AE),
        primaryDim = Color(0xFF0A3D22),
        secondary = Color(0xFFAEEA00),
        gridGreen = Color(0xFF195232),
        tertiary = Color(0xFF2DD4BF),
        tertiaryDim = Color(0xFF103F3A),
        danger = Color(0xFFFF5252),
        warning = Color(0xFFFFD740),
        textPrimary = Color(0xFFECFDF5),
        textSecondary = Color(0xFF86EFAC),
        textMuted = Color(0xFF4B7A60),
        channelColors = listOf(Color(0xFF00E676), Color(0xFF2DD4BF), Color(0xFFAEEA00))
    )

    DspThemeId.CRIMSON_CARBON -> DspPalette(
        id = id,
        background = Color(0xFF0F0A0C),
        surface = Color(0xFF171013),
        panel = Color(0xFF21171B),
        panelElevated = Color(0xFF2C1F24),
        border = Color(0xFF422D35),
        primary = Color(0xFFFF3B4E),
        primaryBright = Color(0xFFFF6B79),
        primaryDim = Color(0xFF57121A),
        secondary = Color(0xFFFFB300),
        gridGreen = Color(0xFF47252B),
        tertiary = Color(0xFF60A5FA),
        tertiaryDim = Color(0xFF172C4B),
        danger = Color(0xFFFF1744),
        warning = Color(0xFFFFD54F),
        textPrimary = Color(0xFFFFF1F2),
        textSecondary = Color(0xFFCDB4BB),
        textMuted = Color(0xFF836870),
        channelColors = listOf(Color(0xFFFF3B4E), Color(0xFF60A5FA), Color(0xFFFFB300))
    )

    DspThemeId.PEARL_STUDIO -> DspPalette(
        id = id,
        background = Color(0xFFF1F4F9),
        surface = Color(0xFFFFFFFF),
        panel = Color(0xFFE6ECF5),
        panelElevated = Color(0xFFD9E2F0),
        border = Color(0xFFCBD5E1),
        primary = Color(0xFF2563EB),
        primaryBright = Color(0xFF1D4ED8),
        primaryDim = Color(0xFFDBEAFE),
        secondary = Color(0xFF059669),
        gridGreen = Color(0xFFCBD5E1),
        tertiary = Color(0xFFEA580C),
        tertiaryDim = Color(0xFFFFEDD5),
        danger = Color(0xFFDC2626),
        warning = Color(0xFFD97706),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF475569),
        textMuted = Color(0xFF64748B),
        channelColors = listOf(Color(0xFF2563EB), Color(0xFFEA580C), Color(0xFF059669))
    )
}
