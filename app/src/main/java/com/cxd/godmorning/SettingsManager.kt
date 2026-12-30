package com.cxd.godmorning

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// 建立一個擴充屬性，讓 Context 可以直接取得 DataStore 實例
val Context.dataStore by preferencesDataStore(name = "user_settings")

// ==========================================
// 全域常數定義 (對應 iOS 的各個 Key Enum)
// ==========================================

object FirebaseKeys {
    const val METADATA = "metadata"
    const val STG_METADATA = "stg-metadata"
    const val STG_DATA = "stg-data"
}

object ViewIDKeys {
    const val SCROLLVIEW_ID = "SCROLLVIEW"
}

// ==========================================
// 本地設定管理員 (對應 iOS 的 @AppStorage)
// ==========================================
class SettingsManager(private val context: Context) {

    // 定義 DataStore 的所有 Key (對應 iOS 的 UserDefaultsDataKeys 與 ColorThemeKey)
    companion object {
        val LOCAL_VERSION = intPreferencesKey("localVersion")
        private val CATALOG_VERSION = intPreferencesKey("catalogVersion")
        val FONT_SIZE = doublePreferencesKey("fontSize")
        val LINE_SPACING_SIZE = doublePreferencesKey("lineSpacingSize")
        val TOGGLE_DARK_MODE = booleanPreferencesKey("toggleDarkMode")
        val ACTIVATE_DARK_MODE = booleanPreferencesKey("activateDarkMode")

        // 🌟 建議：顏色儲存為 Hex String (例如 "#A52A2A")，方便 Theme 套用
        private val READING_PALETTE = stringPreferencesKey("readingPalette")
        val COLOR_KEY = stringPreferencesKey("COLOR_KEY")
    }

    // --- 1. 讀取設定 (轉化為自動監聽的 Flow) ---
    // 提供 iOS 版本的初始預設值
    internal val syncedCatalogVersion = context.dataStore.data.map { it[CATALOG_VERSION] }
    val localVersionFlow: Flow<Int> = context.dataStore.data.map { it[LOCAL_VERSION] ?: 0 }
    val fontSizeFlow: Flow<Double> = context.dataStore.data.map { it[FONT_SIZE] ?: 18.0 }
    val lineSpacingSizeFlow: Flow<Double> = context.dataStore.data.map { it[LINE_SPACING_SIZE] ?: 8.0 }
    val toggleDarkModeFlow: Flow<Boolean> = context.dataStore.data.map { it[TOGGLE_DARK_MODE] ?: false }
    val activateDarkModeFlow: Flow<Boolean> = context.dataStore.data.map { it[ACTIVATE_DARK_MODE] ?: false }

    val readingAppearance: Flow<ReadingAppearance> = context.dataStore.data.map { preferences ->
        val paletteName = preferences[READING_PALETTE]
        val palette = ReadingPalette.entries.firstOrNull { it.name == paletteName }
            ?: ReadingPalette.Morning
        val customAccent = preferences[COLOR_KEY]?.takeUnless {
            paletteName == null && it.equals("#8B5A2B", ignoreCase = true)
        }
        ReadingAppearance(palette, preferences[ACTIVATE_DARK_MODE] ?: false, customAccent)
    }

    // --- 2. 寫入設定 (Suspend 函式，需在協程中呼叫) ---
    internal suspend fun saveSyncedCatalogVersion(version: Int) {
        context.dataStore.edit {
            it[LOCAL_VERSION] = version
            it[CATALOG_VERSION] = version
        }
    }

    internal suspend fun clearSyncedCatalogVersion() {
        context.dataStore.edit {
            it.remove(LOCAL_VERSION)
            it.remove(CATALOG_VERSION)
        }
    }

    suspend fun saveFontSize(size: Double) {
        context.dataStore.edit { it[FONT_SIZE] = size }
    }

    suspend fun saveLineSpacingSize(size: Double) {
        context.dataStore.edit { it[LINE_SPACING_SIZE] = size }
    }

    suspend fun saveToggleDarkMode(toggle: Boolean) {
        context.dataStore.edit { it[TOGGLE_DARK_MODE] = toggle }
    }

    suspend fun saveActivateDarkMode(activate: Boolean) {
        context.dataStore.edit { it[ACTIVATE_DARK_MODE] = activate }
    }

    suspend fun saveReadingPalette(palette: ReadingPalette) {
        context.dataStore.edit { preferences ->
            preferences[READING_PALETTE] = palette.name
            preferences[ACTIVATE_DARK_MODE] = palette.startsDark
            preferences.remove(COLOR_KEY)
        }
    }

    suspend fun saveColorKey(colorHex: String) {
        context.dataStore.edit {
            if (it[READING_PALETTE] == null) it[READING_PALETTE] = ReadingPalette.Morning.name
            it[COLOR_KEY] = colorHex
        }
    }
}