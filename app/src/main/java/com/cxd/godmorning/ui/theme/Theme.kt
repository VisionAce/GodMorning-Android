package com.cxd.godmorning.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// --- 🌟 複寫深色模式 Scheme ---
private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80,
    background = ReadDarkBackground,
    surface = ReadDarkSurface,
    surfaceVariant = ReadDarkSurfaceVariant, // 乾淨的碳灰，切換 Tab 再也不會閃爍藍紫色
    onBackground = ReadDarkOnBackground,
    onSurface = ReadDarkOnBackground
)

// --- 🌟 複寫淺色護眼模式 Scheme ---
private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40,
    background = ReadLightBackground,       // 套用暖米色
    surface = ReadLightSurface,             // 套用米白色卡片
    surfaceVariant = ReadLightSurfaceVariant, // 套用米灰色，阻斷系統藍紫色
    onBackground = ReadLightOnBackground,   // 柔和深灰字
    onSurface = ReadLightOnBackground
)

@Composable
fun FirebaseGetDataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // 🌟 核心修正：將預設值改為 false！
    // 阻斷 Android 12+ Material You 抽取桌布顏色的干擾，完全由我們自定義的顏色盤控制
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    // 由於 dynamicColor 預設改為 false，這裡會直接走我們設定的乾淨 ColorScheme
    val colorScheme = when {
        // 如果外層強行傳入 true，才走系統動態色 (這裡保留相容性，但我們MainActivity沒傳，所以不會走這)
        dynamicColor && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S -> {
            val context = androidx.compose.ui.platform.LocalContext.current
            if (darkTheme) androidx.compose.material3.dynamicDarkColorScheme(context) else androidx.compose.material3.dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}