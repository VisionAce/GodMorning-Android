package com.cxd.godmorning

import androidx.compose.ui.graphics.Color

enum class ReadingPalette(
    val label: String,
    val lightBackground: Color,
    val lightAccent: Color,
    val darkBackground: Color,
    val darkAccent: Color,
    val startsDark: Boolean = false
) {
    Morning("晨光米棕", Color(0xFFF7F4EF), Color(0xFF8B5A2B), Color(0xFF121212), Color(0xFFD6AB80)),
    Forest("松林綠", Color(0xFFF2F5EF), Color(0xFF365B45), Color(0xFF151D18), Color(0xFFA2C7AC)),
    Ocean("靜海藍", Color(0xFFF1F5F8), Color(0xFF315C74), Color(0xFF131C24), Color(0xFF9CC4E0)),
    Night("夜讀暖金", Color(0xFFFBF3E4), Color(0xFF80551E), Color(0xFF191714), Color(0xFFD6AE72), true),
    HighContrast("高對比", Color(0xFFFAF8F3), Color(0xFF123B62), Color(0xFF101820), Color(0xFFC3E5FF));

    fun background(dark: Boolean) = if (dark) darkBackground else lightBackground

    fun accent(dark: Boolean) = if (dark) darkAccent else lightAccent
}

data class ReadingAppearance(
    val palette: ReadingPalette = ReadingPalette.Morning,
    val darkMode: Boolean = false,
    val customAccentHex: String? = null
) {
    val accent: Color
        get() = customAccentHex?.let(ColorUtils::parseHexColor) ?: palette.accent(darkMode)
}
