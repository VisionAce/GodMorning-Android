package com.cxd.godmorning

import androidx.compose.ui.graphics.Color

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