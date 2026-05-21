package com.cxd.godmorning.ui.theme

import androidx.compose.ui.graphics.Color

// --- 舊有的預設顏色 (保留備用) ---
val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)
val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)

// --- 🌟 新增：淺色模式 - 護眼米色系 (iOS 聖經 App 風格) ---
val ReadLightBackground = Color(0xFFF7F4EF)      // 淡淡暖米色背景，極度護眼
val ReadLightSurface = Color(0xFFFFFBF5)         // 卡片用，稍微亮一點的米白
val ReadLightSurfaceVariant = Color(0xFFEDE9E2)  // 點綴/調色盤背景用，穩定的米灰色
val ReadLightOnBackground = Color(0xFF2C2C2C)    // 內文用深灰取代純黑，字體更柔和

// --- 🌟 新增：深色模式 - 沉靜莫蘭迪暗色系 ---
val ReadDarkBackground = Color(0xFF121212)       // 純粹暗色背景
val ReadDarkSurface = Color(0xFF1E1E1E)          // 深色卡片背景
val ReadDarkSurfaceVariant = Color(0xFF2D2D2D)   // 點綴/調色盤背景用，乾淨的碳灰色（移除系統藍紫調）
val ReadDarkOnBackground = Color(0xFFE5E5E5)     // 內文用柔白，夜間不刺眼