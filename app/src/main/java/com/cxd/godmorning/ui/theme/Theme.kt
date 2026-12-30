package com.cxd.godmorning.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.cxd.godmorning.ReadingPalette
import com.cxd.godmorning.forTextOn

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
    palette: ReadingPalette = ReadingPalette.Morning,
    accent: Color = palette.accent(darkTheme),
    content: @Composable () -> Unit
) {
    val colorScheme = remember(darkTheme, palette, accent) {
        val base = if (darkTheme) DarkColorScheme else LightColorScheme
        val background = palette.background(darkTheme)
        val ink = if (palette == ReadingPalette.HighContrast) {
            if (darkTheme) Color.White else Color(0xFF121212)
        } else {
            base.onBackground
        }
        val surface = if (palette == ReadingPalette.Morning) base.surface else {
            lerp(background, Color.White, if (darkTheme) 0.055f else 0.4f)
        }
        val panel = if (palette == ReadingPalette.Morning) base.surfaceVariant else {
            lerp(background, accent, if (darkTheme) 0.12f else 0.09f)
        }
        val primary = accent.forTextOn(surface)
        base.copy(
            background = background,
            surface = surface,
            surfaceVariant = panel,
            surfaceContainerLowest = background,
            surfaceContainerLow = surface,
            surfaceContainer = lerp(surface, panel, 0.33f),
            surfaceContainerHigh = lerp(surface, panel, 0.66f),
            surfaceContainerHighest = panel,
            onBackground = ink,
            onSurface = ink,
            onSurfaceVariant = ink,
            primary = primary,
            onPrimary = Color.White.forTextOn(primary),
            primaryContainer = panel,
            onPrimaryContainer = ink
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
