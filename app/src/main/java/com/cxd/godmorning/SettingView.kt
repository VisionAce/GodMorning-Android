package com.cxd.godmorning

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingView(
    reads: List<ReadData_v2>,
    currentThemeColor: Color,
    themeColorHex: String,
    activateDarkMode: Boolean,        // 改由外部直接傳入固定好的深色狀態，防止開關重置滑動
    settingsManager: SettingsManager  // 接收外部傳入的寫入器
) {
    val scope = rememberCoroutineScope()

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

                ReadingBackupView(titleColor = currentThemeColor)
                Spacer(Modifier.height(16.dp))
                ReadingCloudSyncView(titleColor = currentThemeColor)
                Spacer(modifier = Modifier.height(16.dp))

                // --- Section: 顏色 ---
                Text("顏色", style = MaterialTheme.typography.titleSmall, color = currentThemeColor)
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    // 🌟 修正：移除帶有透明度計算的 .copy(alpha)，直接套用固定的 surfaceVariant，解決卡片初始閃爍問題
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    ColorPickerGrid(
                        selectedColorHex = themeColorHex,
                        onColorSelected = { hex ->
                            scope.launch { settingsManager.saveColorKey(hex) }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // --- Section: 關於 ---
                Text("關於", style = MaterialTheme.typography.titleSmall, color = currentThemeColor)
                OutlinedButton(
                    onClick = { showAboutView = true },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    border = BorderStroke(1.dp, currentThemeColor),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = currentThemeColor)
                ) {
                    Text("關於 ＆ 聯絡方式")
                }

                Spacer(modifier = Modifier.height(16.dp))

                // --- Section: 介面外觀 (深色模式) ---
                Text("介面外觀", style = MaterialTheme.typography.titleSmall, color = currentThemeColor)
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    ListItem(
                        headlineContent = { Text("深色模式", style = MaterialTheme.typography.bodyMedium) },
                        trailingContent = {
                            Switch(
                                checked = activateDarkMode, // 這裡直接使用外層精準的狀態，絕對不會錯亂
                                onCheckedChange = { isChecked ->
                                    scope.launch { settingsManager.saveActivateDarkMode(isChecked) }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = currentThemeColor,
                                    uncheckedThumbColor = Color.Gray,
                                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            )
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // --- Section: 文本設定 ---
                Text("文本設定", style = MaterialTheme.typography.titleSmall, color = currentThemeColor)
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
                Text("顯示預覽", style = MaterialTheme.typography.titleSmall, color = currentThemeColor)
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
                        color = currentThemeColor,
                        modifier = Modifier.padding(16.dp)
                    )
                }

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerGrid(
    selectedColorHex: String,
    onColorSelected: (String) -> Unit
) {
    val colorOptions = listOf(
        "#8B5A2B", "#2196F3", "#4CAF50", "#E91E63", "#9C27B0", "#FF9800", "#607D8B",
        "#A52A2A", "#3A6073", "#4A6B53", "#9E768F", "#6E5773", "#D291BC", "#4E5A65"
    )

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        maxItemsInEachRow = 7
    ) {
        colorOptions.forEach { hex ->
            val color = Color(android.graphics.Color.parseColor(hex))
            val isSelected = hex.lowercase() == selectedColorHex.lowercase()

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (isSelected) 3.dp else 0.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                        shape = CircleShape
                    )
                    .clickable { onColorSelected(hex) }
            )
        }
    }
}
