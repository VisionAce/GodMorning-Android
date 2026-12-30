package com.cxd.godmorning

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingView(
    reads: List<ReadData_v2>,
    currentThemeColor: Color,
    appearance: ReadingAppearance,
    settingsManager: SettingsManager  // 接收外部傳入的寫入器
) {
    val scope = rememberCoroutineScope()
    val accentText = currentThemeColor.forTextOn(MaterialTheme.colorScheme.background)

    // --- 1. 讀取目前的設定值 (從 DataStore) ---
    val fontSize by settingsManager.fontSizeFlow.collectAsState(initial = 18.0)
    val lineSpacing by settingsManager.lineSpacingSizeFlow.collectAsState(initial = 8.0)

    // 控制頁面切換與選單狀態
    var showAboutView by remember { mutableStateOf(false) }
    var showDeveloperMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = showAboutView) { showAboutView = false }

    // --- 導覽邏輯 ---
    if (showAboutView) {
        // 🌟 修正：將 currentThemeColor 傳遞下去給 AboutView，確保內部顏色完美去閃爍
        AboutView(
            currentThemeColor = currentThemeColor,
            onBack = { showAboutView = false }
        )
    } else {
        Scaffold(
            // 🌟 修正：強制讓 Scaffold 的容器底色連結到全域主題的 background（護眼米色 / 沉靜暗黑）
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = { Text("設定", fontWeight = FontWeight.Bold) },
                    // 🌟 修正：頂部標題列底色也跟背景融為一體，使米色背景完美全域通透
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                Text("閱讀設定", style = MaterialTheme.typography.titleSmall, color = accentText)
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("字級: ${fontSize.toInt()}", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = fontSize.toFloat(),
                            onValueChange = { scope.launch { settingsManager.saveFontSize(it.toDouble()) } },
                            valueRange = 18f..50f,
                            colors = SliderDefaults.colors(thumbColor = currentThemeColor, activeTrackColor = currentThemeColor)
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text("行距: ${lineSpacing.toInt()}", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = lineSpacing.toFloat(),
                            onValueChange = { scope.launch { settingsManager.saveLineSpacingSize(it.toDouble()) } },
                            valueRange = 8f..20f,
                            colors = SliderDefaults.colors(thumbColor = currentThemeColor, activeTrackColor = currentThemeColor)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // --- Section: 顯示預覽 ---
                Text("顯示預覽", style = MaterialTheme.typography.titleSmall, color = accentText)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onLongPress = { showDeveloperMenu = true }
                            )
                        },
                    // 🌟 修正：同樣移除帶有透明度計算的 .copy(alpha)，直接使用固定的 surfaceVariant
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Text(
                        text = "哥林多前書 10:23-24 RCUV\n\n「凡事都可行」，但不都有益處。「凡事都可行」，但不都造就人。 無論甚麼人，不要求自己的益處，而要求別人的益處。",
                        fontSize = fontSize.sp,
                        lineHeight = (fontSize + lineSpacing).sp,
                        color = currentThemeColor.forTextOn(MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.padding(16.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))
                ReadingPalettePicker(
                    appearance = appearance,
                    onPaletteSelected = { palette -> scope.launch { settingsManager.saveReadingPalette(palette) } },
                    onAccentSelected = { hex -> scope.launch { settingsManager.saveColorKey(hex) } },
                    onDarkModeChange = { dark -> scope.launch { settingsManager.saveActivateDarkMode(dark) } }
                )

                Spacer(Modifier.height(16.dp))
                Text("備份與同步", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                ReadingCloudSyncView(titleColor = accentText)
                Spacer(Modifier.height(16.dp))
                ReadingBackupView(titleColor = accentText)
                Spacer(Modifier.height(16.dp))

                // --- Section: 關於 ---
                Text("關於", style = MaterialTheme.typography.titleSmall, color = accentText)
                OutlinedButton(
                    onClick = { showAboutView = true },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    border = BorderStroke(1.dp, currentThemeColor),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accentText)
                ) {
                    Text("關於 ＆ 聯絡方式")
                }

                Spacer(modifier = Modifier.height(16.dp))

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    // --- 底部彈窗：開發者選單 ---
    if (showDeveloperMenu) {
        ModalBottomSheet(
            onDismissRequest = { showDeveloperMenu = false },
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            DeveloperView(
                reads = reads,
                onDismiss = { showDeveloperMenu = false }
            )
        }
    }
}

@Composable
private fun ReadingPalettePicker(
    appearance: ReadingAppearance,
    onPaletteSelected: (ReadingPalette) -> Unit,
    onAccentSelected: (String) -> Unit,
    onDarkModeChange: (Boolean) -> Unit
) {
    var showMoreColors by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val accent = appearance.accent

    Text("閱讀配色", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.background,
        contentColor = colors.onBackground,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                appearance.palette.label,
                color = accent.forTextOn(colors.background),
                style = MaterialTheme.typography.titleSmall
            )
            Text("在安靜中閱讀，留一點時間思想今天的話。")
            Surface(
                color = accent,
                contentColor = Color.White.forTextOn(accent),
                shape = MaterialTheme.shapes.small
            ) {
                Text("週一", Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            }
        }
    }
    ListItem(
        headlineContent = { Text("深色模式") },
        colors = ListItemDefaults.colors(containerColor = colors.background),
        trailingContent = {
            Switch(
                checked = appearance.darkMode,
                onCheckedChange = onDarkModeChange,
                modifier = Modifier.semantics { contentDescription = "深色模式" }
            )
        }
    )
    Column(Modifier.selectableGroup()) {
        ReadingPalette.entries.forEach { palette ->
            val selected = appearance.palette == palette
            ListItem(
                headlineContent = { Text(palette.label) },
                leadingContent = { RadioButton(selected = selected, onClick = null) },
                trailingContent = {
                    val dark = if (selected) appearance.darkMode else palette.startsDark
                    val background = palette.background(dark)
                    Box(
                        Modifier.size(width = 44.dp, height = 26.dp)
                            .clip(CircleShape)
                            .background(background)
                            .border(1.dp, colors.outline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(14.dp).background(palette.accent(dark), CircleShape))
                    }
                },
                colors = ListItemDefaults.colors(containerColor = colors.background),
                modifier = Modifier.selectable(
                    selected = selected,
                    role = Role.RadioButton,
                    onClick = { onPaletteSelected(palette) }
                )
            )
        }
    }
    OutlinedButton(onClick = { showMoreColors = !showMoreColors }) {
        Text(if (showMoreColors) "收起更多強調色" else "更多強調色")
    }
    if (showMoreColors) {
        ColorPickerGrid(
            selectedColorHex = appearance.customAccentHex,
            onColorSelected = onAccentSelected
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPickerGrid(selectedColorHex: String?, onColorSelected: (String) -> Unit) {
    val colorOptions = listOf(
        "米棕" to "#8B5A2B", "亮藍" to "#2196F3", "鮮綠" to "#4CAF50", "桃紅" to "#E91E63",
        "紫色" to "#9C27B0", "橘色" to "#FF9800", "藍灰" to "#607D8B", "磚紅" to "#A52A2A",
        "深湖藍" to "#3A6073", "松綠" to "#4A6B53", "藕紫" to "#9E768F", "深紫灰" to "#6E5773",
        "淺粉紫" to "#D291BC", "石板灰" to "#4E5A65"
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        maxItemsInEachRow = 7
    ) {
        colorOptions.forEach { (label, hex) ->
            val color = ColorUtils.parseHexColor(hex)
            val isSelected = hex.equals(selectedColorHex, ignoreCase = true)
            Box(
                modifier = Modifier.size(48.dp)
                    .selectable(isSelected, role = Role.RadioButton, onClick = { onColorSelected(hex) })
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.size(34.dp)
                        .background(color, CircleShape)
                        .border(
                            if (isSelected) 3.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                            CircleShape
                        )
                )
            }
        }
    }
}
