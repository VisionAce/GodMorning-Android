package com.cxd.godmorning

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

object ColorUtils {
    /**
     * 將 Hex 字串 (例如 "#8B5A2B") 解析為 Compose 的 Color 物件
     * 如果解析失敗，將退回到全 App 統一的護眼琥珀木棕
     */
    fun parseHexColor(hex: String): Color {
        return try {
            Color(android.graphics.Color.parseColor(hex))
        } catch (e: Exception) {
            // 🌟 修正：同步改為高雅系預設色，確保萬無一失
            Color(0xFF8B5A2B)
        }
    }
}
internal fun Color.forTextOn(background: Color): Color {
    val backgroundLuminance = background.luminance()
    val fallback = if (backgroundLuminance > 0.179f) Color.Black else Color.White
    for (step in 0..10) {
        val candidate = lerp(this, fallback, step / 10f)
        val luminance = candidate.luminance()
        val contrast = (maxOf(luminance, backgroundLuminance) + 0.05f) /
            (minOf(luminance, backgroundLuminance) + 0.05f)
        if (contrast >= 4.5f) return candidate
    }
    return fallback
}
